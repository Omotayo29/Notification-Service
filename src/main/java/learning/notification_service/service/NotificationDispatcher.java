package learning.notification_service.service;

import learning.notification_service.exception.NotificationChannelUnavailableException;
import learning.notification_service.exception.NotificationDeliveryException;
import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationChannel;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificationDispatcher {
    private final Map<NotificationChannel, NotificationSender> senders;

    public NotificationDispatcher(List<NotificationSender> configuredSenders) {
        Map<NotificationChannel, NotificationSender> senderMap = new EnumMap<>(NotificationChannel.class);
        for (NotificationSender sender : configuredSenders) {
            NotificationSender previous = senderMap.put(sender.channel(), sender);
            if (previous != null) {
                throw new IllegalStateException("More than one sender configured for " + sender.channel());
            }
        }
        this.senders = Map.copyOf(senderMap);
    }

    public void validateAvailable(NotificationChannel channel) {
        senderFor(channel).validateAvailable();
    }

    public void send(Notification notification) {
        senderFor(notification.getChannel()).send(notification);
    }

    private NotificationSender senderFor(NotificationChannel channel) {
        NotificationSender sender = senders.get(channel);
        if (sender == null) {
            throw new NotificationDeliveryException(
                    "No sender is configured for " + channel,
                    new NotificationChannelUnavailableException("No delivery provider is configured"));
        }
        return sender;
    }
}
