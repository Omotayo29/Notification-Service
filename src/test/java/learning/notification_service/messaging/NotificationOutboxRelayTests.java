package learning.notification_service.messaging;

import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationChannel;
import learning.notification_service.model.NotificationOutboxEntry;
import learning.notification_service.repo.NotificationOutboxRepository;
import learning.notification_service.repo.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationOutboxRelayTests {

    @Test
    void publishesCommittedEntryAndMarksItPublished() {
        UUID notificationId = UUID.randomUUID();
        NotificationOutboxEntry entry = outboxEntry(notificationId);
        Notification notification = notification(notificationId);
        NotificationOutboxRepository outboxRepository = mock(NotificationOutboxRepository.class);
        NotificationRepository notificationRepository = mock(NotificationRepository.class);
        NotificationPublisher publisher = mock(NotificationPublisher.class);
        when(outboxRepository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc())
                .thenReturn(List.of(entry));
        when(notificationRepository.findById(notificationId)).thenReturn(Optional.of(notification));

        NotificationOutboxRelay relay = new NotificationOutboxRelay(
                outboxRepository,
                notificationRepository,
                publisher);
        relay.publishPendingNotifications();

        assertNotNull(entry.getPublishedAt());
        verify(publisher).publishNotification(notification);
        verify(outboxRepository).save(entry);
    }

    @Test
    void leavesEntryPendingWhenRabbitPublishFails() {
        UUID notificationId = UUID.randomUUID();
        NotificationOutboxEntry entry = outboxEntry(notificationId);
        Notification notification = notification(notificationId);
        NotificationOutboxRepository outboxRepository = mock(NotificationOutboxRepository.class);
        NotificationRepository notificationRepository = mock(NotificationRepository.class);
        NotificationPublisher publisher = mock(NotificationPublisher.class);
        when(outboxRepository.findTop100ByPublishedAtIsNullOrderByCreatedAtAsc())
                .thenReturn(List.of(entry));
        when(notificationRepository.findById(notificationId)).thenReturn(Optional.of(notification));
        doThrow(new AmqpException("RabbitMQ unavailable"))
                .when(publisher).publishNotification(notification);

        NotificationOutboxRelay relay = new NotificationOutboxRelay(
                outboxRepository,
                notificationRepository,
                publisher);
        relay.publishPendingNotifications();

        assertNull(entry.getPublishedAt());
        verify(outboxRepository, never()).save(entry);
    }

    private NotificationOutboxEntry outboxEntry(UUID notificationId) {
        NotificationOutboxEntry entry = new NotificationOutboxEntry();
        entry.setNotificationId(notificationId);
        return entry;
    }

    private Notification notification(UUID id) {
        Notification notification = new Notification();
        notification.setId(id);
        notification.setChannel(NotificationChannel.EMAIL);
        return notification;
    }
}
