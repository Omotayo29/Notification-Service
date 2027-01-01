package learning.notification_service.service;

import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationChannel;

public interface NotificationSender {
    NotificationChannel channel();

    void validateAvailable();

    void send(Notification notification);
}
