package learning.notification_service.service;

import learning.notification_service.exception.DeadLetterRequeueException;
import learning.notification_service.mapping.Mapping;
import learning.notification_service.mapping.ResponseDTO.NotificationResponseDTO;
import learning.notification_service.messaging.NotificationPublisher;
import learning.notification_service.model.DeadLetterRecord;
import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationChannel;
import learning.notification_service.model.NotificationStatus;
import learning.notification_service.repo.DeadLetterRecordRepository;
import learning.notification_service.repo.NotificationRepository;
import learning.notification_service.service.NotificationStatusHistoryService;
import learning.notification_service.service.NotificationMetrics;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DeadLetterAdminServiceTests {

    @Test
    void requeueResetsFailedNotificationAndPublishesItAgain() {
        UUID recordId = UUID.randomUUID();
        UUID notificationId = UUID.randomUUID();
        DeadLetterRecord record = new DeadLetterRecord();
        record.setId(recordId);
        record.setNotificationId(notificationId.toString());

        Notification notification = new Notification();
        notification.setId(notificationId);
        notification.setChannel(NotificationChannel.EMAIL);
        notification.setStatus(NotificationStatus.FAILED);
        notification.setSentAt(OffsetDateTime.now());

        DeadLetterRecordRepository deadLetterRepository = mock(DeadLetterRecordRepository.class);
        NotificationRepository notificationRepository = mock(NotificationRepository.class);
        NotificationPublisher publisher = mock(NotificationPublisher.class);
        Mapping mapping = mock(Mapping.class);
        NotificationStatusHistoryService statusHistoryService = mock(NotificationStatusHistoryService.class);
        NotificationMetrics metrics = mock(NotificationMetrics.class);
        NotificationResponseDTO response = new NotificationResponseDTO();

        when(deadLetterRepository.findById(recordId)).thenReturn(Optional.of(record));
        when(notificationRepository.findById(notificationId)).thenReturn(Optional.of(notification));
        when(statusHistoryService.transition(
                notification,
                NotificationStatus.QUEUED,
                "Manually requeued from the dead-letter administration endpoint"))
                .thenAnswer(invocation -> {
                    notification.setStatus(NotificationStatus.QUEUED);
                    return notification;
                });
        when(mapping.NotificationtoNotificationResponseDTO(notification)).thenReturn(response);

        DeadLetterAdminService service = new DeadLetterAdminService(
                deadLetterRepository,
                notificationRepository,
                publisher,
                mapping,
                statusHistoryService,
                metrics);

        NotificationResponseDTO result = service.requeue(recordId);

        assertEquals(response, result);
        assertEquals(NotificationStatus.QUEUED, notification.getStatus());
        assertEquals(0, notification.getAttemptCount());
        assertNull(notification.getSentAt());
        assertNotNull(record.getRequeuedAt());
        verify(publisher).publishNotification(notification);
        verify(deadLetterRepository).save(record);
    }

    @Test
    void requeueRejectsRecordThatWasAlreadyRequeued() {
        UUID recordId = UUID.randomUUID();
        DeadLetterRecord record = new DeadLetterRecord();
        record.setId(recordId);
        record.setRequeuedAt(OffsetDateTime.now());

        DeadLetterRecordRepository deadLetterRepository = mock(DeadLetterRecordRepository.class);
        NotificationRepository notificationRepository = mock(NotificationRepository.class);
        NotificationPublisher publisher = mock(NotificationPublisher.class);
        Mapping mapping = mock(Mapping.class);
        NotificationStatusHistoryService statusHistoryService = mock(NotificationStatusHistoryService.class);
        NotificationMetrics metrics = mock(NotificationMetrics.class);
        when(deadLetterRepository.findById(recordId)).thenReturn(Optional.of(record));

        DeadLetterAdminService service = new DeadLetterAdminService(
                deadLetterRepository,
                notificationRepository,
                publisher,
                mapping,
                statusHistoryService,
                metrics);

        assertThrows(DeadLetterRequeueException.class, () -> service.requeue(recordId));
        verify(publisher, never()).publishNotification(org.mockito.ArgumentMatchers.any());
    }
}
