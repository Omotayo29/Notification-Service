package learning.notification_service.messaging;

import com.rabbitmq.client.Channel;
import learning.notification_service.config.RabbitConfiguration;
import learning.notification_service.exception.NotificationDeliveryException;
import learning.notification_service.mapping.Mapping;
import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationChannel;
import learning.notification_service.model.NotificationStatus;
import learning.notification_service.repo.NotificationRepository;
import learning.notification_service.repo.NotificationStatusHistoryRepository;
import learning.notification_service.service.NotificationDispatcher;
import learning.notification_service.service.NotificationMetrics;
import learning.notification_service.service.NotificationStatusHistoryService;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.MethodRabbitListenerEndpoint;
import org.springframework.amqp.rabbit.listener.api.ChannelAwareMessageListener;
import org.springframework.amqp.rabbit.listener.adapter.AmqpMessageHandlerMethodFactory;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.converter.GenericMessageConverter;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class NotificationConsumerTests {

    @Test
    void rabbitListenerAdapterResolvesDeliveryTagAndAcknowledgesMessage() throws Exception {
        UUID id = UUID.randomUUID();
        Notification notification = pendingNotification(id, NotificationChannel.EMAIL);
        notification.setStatus(NotificationStatus.SENT);
        NotificationRepository repository = mock(NotificationRepository.class);
        NotificationStatusHistoryRepository historyRepository = mock(NotificationStatusHistoryRepository.class);
        NotificationDispatcher dispatcher = mock(NotificationDispatcher.class);
        NotificationMetrics metrics = mock(NotificationMetrics.class);
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        Channel channel = mock(Channel.class);
        when(repository.findById(id)).thenReturn(Optional.of(notification));

        NotificationConsumer consumer = new NotificationConsumer(
                repository,
                dispatcher,
                new NotificationStatusHistoryService(repository, historyRepository, new Mapping()),
                metrics,
                rabbitTemplate);
        Method listenerMethod = NotificationConsumer.class.getMethod(
                "consumeNotification",
                String.class,
                Integer.class,
                Channel.class,
                long.class);
        ExposedRabbitListenerEndpoint endpoint = new ExposedRabbitListenerEndpoint();
        endpoint.setBean(consumer);
        endpoint.setMethod(listenerMethod);
        AmqpMessageHandlerMethodFactory handlerMethodFactory = new AmqpMessageHandlerMethodFactory();
        handlerMethodFactory.setMessageConverter(new GenericMessageConverter());
        handlerMethodFactory.afterPropertiesSet();
        endpoint.setMessageHandlerMethodFactory(handlerMethodFactory);
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_TEXT_PLAIN);
        properties.setHeader(RabbitConfiguration.EMAIL_ATTEMPT_HEADER, 1);
        properties.setDeliveryTag(45L);
        Message message = new Message(id.toString().getBytes(StandardCharsets.UTF_8), properties);

        ChannelAwareMessageListener listener =
                (ChannelAwareMessageListener) endpoint.createListener();
        listener.onMessage(message, channel);

        verify(channel).basicAck(45L, false);
        verifyNoMoreInteractions(channel);
    }

    @Test
    void successfulDeliveryMarksNotificationSentAndRecordsHistory() {
        UUID id = UUID.randomUUID();
        Notification notification = pendingNotification(id, NotificationChannel.EMAIL);
        NotificationRepository repository = mock(NotificationRepository.class);
        NotificationStatusHistoryRepository historyRepository = mock(NotificationStatusHistoryRepository.class);
        NotificationDispatcher dispatcher = mock(NotificationDispatcher.class);
        NotificationMetrics metrics = mock(NotificationMetrics.class);
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        when(repository.findById(id)).thenReturn(Optional.of(notification));
        when(repository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        NotificationStatusHistoryService historyService = new NotificationStatusHistoryService(
                repository,
                historyRepository,
                new Mapping());
        NotificationConsumer consumer = new NotificationConsumer(
                repository,
                dispatcher,
                historyService,
                metrics,
                rabbitTemplate);
        consumer.processNotification(id.toString(), 1);

        assertEquals(NotificationStatus.SENT, notification.getStatus());
        assertEquals(1, notification.getAttemptCount());
        assertNotNull(notification.getSentAt());
        verify(dispatcher).send(notification);
        verify(repository, times(2)).save(notification);
        verify(historyRepository, times(2)).save(any());
        verifyNoInteractions(rabbitTemplate);
    }

    @Test
    void failedSmsDeliveryRetriesTwiceThenMovesToDeadLetterQueue() {
        UUID id = UUID.randomUUID();
        Notification notification = pendingNotification(id, NotificationChannel.SMS);
        NotificationRepository repository = mock(NotificationRepository.class);
        NotificationStatusHistoryRepository historyRepository = mock(NotificationStatusHistoryRepository.class);
        NotificationDispatcher dispatcher = mock(NotificationDispatcher.class);
        NotificationMetrics metrics = mock(NotificationMetrics.class);
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        when(repository.findById(id)).thenReturn(Optional.of(notification));
        when(repository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new NotificationDeliveryException("SMS send failed", new RuntimeException()))
                .when(dispatcher).send(notification);

        NotificationStatusHistoryService historyService = new NotificationStatusHistoryService(
                repository,
                historyRepository,
                new Mapping());
        NotificationConsumer consumer = new NotificationConsumer(
                repository,
                dispatcher,
                historyService,
                metrics,
                rabbitTemplate);
        consumer.processNotification(id.toString(), 1);
        consumer.processNotification(id.toString(), 2);
        consumer.processNotification(id.toString(), 3);

        assertEquals(NotificationStatus.FAILED, notification.getStatus());
        assertEquals(3, notification.getAttemptCount());
        verify(dispatcher, times(RabbitConfiguration.MAX_DELIVERY_ATTEMPTS)).send(notification);
        verify(rabbitTemplate).convertAndSend(
                eq(""),
                eq(RabbitConfiguration.SMS_RETRY_AFTER_FIRST_ATTEMPT_QUEUE),
                eq(id.toString()),
                any(MessagePostProcessor.class));
        verify(rabbitTemplate).convertAndSend(
                eq(""),
                eq(RabbitConfiguration.SMS_RETRY_AFTER_SECOND_ATTEMPT_QUEUE),
                eq(id.toString()),
                any(MessagePostProcessor.class));
        verify(rabbitTemplate).convertAndSend(
                eq(RabbitConfiguration.DEAD_LETTER_EXCHANGE),
                eq(RabbitConfiguration.EMAIL_DEAD_LETTER_ROUTING_KEY),
                eq(id.toString()),
                any(MessagePostProcessor.class));
    }

    private Notification pendingNotification(UUID id, NotificationChannel channel) {
        Notification notification = new Notification();
        notification.setId(id);
        notification.setChannel(channel);
        notification.setStatus(NotificationStatus.QUEUED);
        return notification;
    }

    private static class ExposedRabbitListenerEndpoint extends MethodRabbitListenerEndpoint {
        ChannelAwareMessageListener createListener() {
            return (ChannelAwareMessageListener) super.createMessageListener(null);
        }
    }
}
