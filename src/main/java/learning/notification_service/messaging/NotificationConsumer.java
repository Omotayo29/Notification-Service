package learning.notification_service.messaging;

import com.rabbitmq.client.Channel;
import learning.notification_service.config.RabbitConfiguration;
import learning.notification_service.exception.NotificationDeliveryException;
import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationChannel;
import learning.notification_service.model.NotificationStatus;
import learning.notification_service.repo.NotificationRepository;
import learning.notification_service.service.NotificationDispatcher;
import learning.notification_service.service.NotificationMetrics;
import learning.notification_service.service.NotificationStatusHistoryService;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.io.IOException;
import java.util.UUID;

@Component
public class NotificationConsumer {
    private static final Logger logger = LoggerFactory.getLogger(NotificationConsumer.class);

    private final NotificationRepository notificationRepository;
    private final NotificationDispatcher notificationDispatcher;
    private final NotificationStatusHistoryService statusHistoryService;
    private final NotificationMetrics notificationMetrics;
    private final RabbitTemplate rabbitTemplate;

    public NotificationConsumer(
            NotificationRepository notificationRepository,
            NotificationDispatcher notificationDispatcher,
            NotificationStatusHistoryService statusHistoryService,
            NotificationMetrics notificationMetrics,
            RabbitTemplate rabbitTemplate) {
        this.notificationRepository = notificationRepository;
        this.notificationDispatcher = notificationDispatcher;
        this.statusHistoryService = statusHistoryService;
        this.notificationMetrics = notificationMetrics;
        this.rabbitTemplate = rabbitTemplate;
    }

    @RabbitListener(
            queues = {RabbitConfiguration.EMAIL_QUEUE, RabbitConfiguration.SMS_QUEUE},
            ackMode = "MANUAL")
    public void consumeNotification(
            String notificationId,
            @Header(name = RabbitConfiguration.EMAIL_ATTEMPT_HEADER, required = false) Integer attemptHeader,
            Channel channel,
            @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        try {
            processNotification(notificationId, attemptHeader);
        } catch (RuntimeException exception) {
            logger.error("Unexpected notification processing failure; requeuing message {}", notificationId, exception);
            channel.basicNack(deliveryTag, false, true);
            return;
        }
        channel.basicAck(deliveryTag, false);
    }

    void processNotification(String notificationId, Integer attemptHeader) {
        int attempt = attemptHeader == null ? 1 : attemptHeader;
        UUID id;
        try {
            id = UUID.fromString(notificationId);
        } catch (IllegalArgumentException exception) {
            logger.error("Rejecting notification queue message with invalid ID: {}", notificationId);
            publishDeadLetter(notificationId, "Invalid notification ID", attempt);
            return;
        }

        Notification notification = notificationRepository.findById(id).orElse(null);
        if (notification == null) {
            logger.error("Dead-lettering message for missing notification: {}", id);
            publishDeadLetter(notificationId, "Notification not found", attempt);
            return;
        }

        if (attempt < 1 || attempt > RabbitConfiguration.MAX_DELIVERY_ATTEMPTS) {
            notification.setAttemptCount(attempt);
            statusHistoryService.transition(
                    notification,
                    NotificationStatus.FAILED,
                    "Invalid delivery attempt count: " + attempt);
            publishDeadLetter(notificationId, "Invalid delivery attempt count: " + attempt, attempt);
            return;
        }

        if (notification.getStatus() != NotificationStatus.QUEUED
                && notification.getStatus() != NotificationStatus.RETRYING
                && notification.getStatus() != NotificationStatus.SENDING) {
            logger.info("Skipping notification {} because its status is {}", id, notification.getStatus());
            return;
        }

        notification.setAttemptCount(attempt);
        statusHistoryService.transition(notification, NotificationStatus.SENDING, "Delivery attempt started");
        notificationMetrics.deliveryAttempted(notification.getChannel());

        try {
            notificationDispatcher.send(notification);
        } catch (NotificationDeliveryException exception) {
            if (attempt < RabbitConfiguration.MAX_DELIVERY_ATTEMPTS) {
                statusHistoryService.transition(
                        notification,
                        NotificationStatus.RETRYING,
                        "Delivery attempt " + attempt + " failed");
                publishRetry(notification);
                notificationMetrics.deliveryRetried(notification.getChannel());
                logger.warn(
                        "{} delivery attempt {} failed for notification {}; queued attempt {}",
                        notification.getChannel(),
                        attempt,
                        id,
                        attempt + 1,
                        exception);
                return;
            }

            statusHistoryService.transition(
                    notification,
                    NotificationStatus.FAILED,
                    "Delivery failed after " + attempt + " attempts");
            publishDeadLetter(
                    notificationId,
                    notification.getChannel() + " delivery failed after " + attempt + " attempts",
                    attempt);
            notificationMetrics.deliveryFailed(notification.getChannel());
            notificationMetrics.deadLettered(notification.getChannel());
            logger.error(
                    "{} delivery failed after {} attempts for notification {}",
                    notification.getChannel(),
                    attempt,
                    id,
                    exception);
            return;
        }

        notification.setAttemptCount(attempt);
        notification.setSentAt(OffsetDateTime.now());
        statusHistoryService.transition(notification, NotificationStatus.SENT, "Delivery completed");
        notificationMetrics.delivered(notification.getChannel());
    }

    private void publishRetry(Notification notification) {
        int failedAttempt = notification.getAttemptCount();
        String retryQueue = retryQueue(notification.getChannel(), failedAttempt);
        rabbitTemplate.convertAndSend(
                "",
                retryQueue,
                notification.getId().toString(),
                message -> {
                    message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    message.getMessageProperties().setHeader(
                            RabbitConfiguration.EMAIL_ATTEMPT_HEADER,
                            failedAttempt + 1);
                    return message;
                });
    }

    private String retryQueue(NotificationChannel channel, int failedAttempt) {
        if (channel == NotificationChannel.SMS) {
            return failedAttempt == 1
                    ? RabbitConfiguration.SMS_RETRY_AFTER_FIRST_ATTEMPT_QUEUE
                    : RabbitConfiguration.SMS_RETRY_AFTER_SECOND_ATTEMPT_QUEUE;
        }
        return failedAttempt == 1
                ? RabbitConfiguration.EMAIL_RETRY_AFTER_FIRST_ATTEMPT_QUEUE
                : RabbitConfiguration.EMAIL_RETRY_AFTER_SECOND_ATTEMPT_QUEUE;
    }

    private void publishDeadLetter(String notificationId, String reason, int attempt) {
        rabbitTemplate.convertAndSend(
                RabbitConfiguration.DEAD_LETTER_EXCHANGE,
                RabbitConfiguration.EMAIL_DEAD_LETTER_ROUTING_KEY,
                notificationId,
                message -> {
                    message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    message.getMessageProperties().setHeader("x-dead-letter-reason", reason);
                    message.getMessageProperties().setHeader(RabbitConfiguration.EMAIL_ATTEMPT_HEADER, attempt);
                    return message;
                });
    }
}
