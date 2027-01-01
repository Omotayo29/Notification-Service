package learning.notification_service.messaging;

import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationOutboxEntry;
import learning.notification_service.repo.NotificationOutboxRepository;
import learning.notification_service.repo.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;

@Component
public class NotificationOutboxRelay {
    private static final Logger logger = LoggerFactory.getLogger(NotificationOutboxRelay.class);

    private final NotificationOutboxRepository outboxRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationPublisher notificationPublisher;

    public NotificationOutboxRelay(
            NotificationOutboxRepository outboxRepository,
            NotificationRepository notificationRepository,
            NotificationPublisher notificationPublisher) {
        this.outboxRepository = outboxRepository;
        this.notificationRepository = notificationRepository;
        this.notificationPublisher = notificationPublisher;
    }

    @Scheduled(fixedDelayString = "${notification.outbox.poll-interval-ms:1000}")
    public void publishPendingNotifications() {
        for (NotificationOutboxEntry entry : outboxRepository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc()) {
            Notification notification = notificationRepository.findById(entry.getNotificationId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Outbox entry references missing notification " + entry.getNotificationId()));
            try {
                notificationPublisher.publishNotification(notification);
            } catch (AmqpException exception) {
                logger.error(
                        "Could not publish notification {} from the outbox; it will be retried",
                        notification.getId(),
                        exception);
                break;
            }
            entry.setPublishedAt(OffsetDateTime.now());
            outboxRepository.save(entry);
        }
    }
}
