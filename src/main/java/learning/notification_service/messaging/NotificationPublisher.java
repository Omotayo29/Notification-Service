package learning.notification_service.messaging;

import learning.notification_service.config.RabbitConfiguration;
import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationChannel;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class NotificationPublisher {
    private final RabbitTemplate rabbitTemplate;

    public NotificationPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishNotification(Notification notification) {
        String routingKey = notification.getChannel() == NotificationChannel.SMS
                ? RabbitConfiguration.SMS_ROUTING_KEY
                : RabbitConfiguration.EMAIL_ROUTING_KEY;
        rabbitTemplate.convertAndSend(
                RabbitConfiguration.NOTIFICATION_EXCHANGE,
                routingKey,
                notification.getId().toString(),
                message -> {
                    message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    message.getMessageProperties().setHeader(RabbitConfiguration.EMAIL_ATTEMPT_HEADER, 1);
                    return message;
                });
    }
}
