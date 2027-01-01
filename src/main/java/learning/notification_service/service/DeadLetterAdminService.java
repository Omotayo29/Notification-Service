package learning.notification_service.service;

import learning.notification_service.exception.DeadLetterRecordNotFoundException;
import learning.notification_service.exception.DeadLetterRequeueException;
import learning.notification_service.mapping.Mapping;
import learning.notification_service.mapping.ResponseDTO.DeadLetterRecordResponseDTO;
import learning.notification_service.mapping.ResponseDTO.NotificationResponseDTO;
import learning.notification_service.messaging.NotificationPublisher;
import learning.notification_service.model.DeadLetterRecord;
import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationStatus;
import learning.notification_service.repo.DeadLetterRecordRepository;
import learning.notification_service.repo.NotificationRepository;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class DeadLetterAdminService {
    private final DeadLetterRecordRepository deadLetterRecordRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationPublisher notificationPublisher;
    private final Mapping mapping;
    private final NotificationStatusHistoryService statusHistoryService;
    private final NotificationMetrics notificationMetrics;

    public DeadLetterAdminService(
            DeadLetterRecordRepository deadLetterRecordRepository,
            NotificationRepository notificationRepository,
            NotificationPublisher notificationPublisher,
            Mapping mapping,
            NotificationStatusHistoryService statusHistoryService,
            NotificationMetrics notificationMetrics) {
        this.deadLetterRecordRepository = deadLetterRecordRepository;
        this.notificationRepository = notificationRepository;
        this.notificationPublisher = notificationPublisher;
        this.mapping = mapping;
        this.statusHistoryService = statusHistoryService;
        this.notificationMetrics = notificationMetrics;
    }

    public List<DeadLetterRecordResponseDTO> listUnresolved() {
        return deadLetterRecordRepository.findByRequeuedAtIsNullOrderByDeadLetteredAtDesc()
                .stream()
                .map(mapping::deadLetterRecordToResponseDTO)
                .toList();
    }

    public NotificationResponseDTO requeue(UUID deadLetterRecordId) {
        DeadLetterRecord deadLetterRecord = deadLetterRecordRepository.findById(deadLetterRecordId)
                .orElseThrow(() -> new DeadLetterRecordNotFoundException(
                        "Dead-letter record not found: " + deadLetterRecordId));

        if (deadLetterRecord.getRequeuedAt() != null) {
            throw new DeadLetterRequeueException("This dead-letter record has already been requeued");
        }

        UUID notificationId;
        try {
            notificationId = UUID.fromString(deadLetterRecord.getNotificationId());
        } catch (IllegalArgumentException exception) {
            throw new DeadLetterRequeueException(
                    "The dead-lettered message does not contain a valid notification ID");
        }

        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new DeadLetterRequeueException(
                        "The original notification no longer exists"));

        if (notification.getStatus() != NotificationStatus.FAILED) {
            throw new DeadLetterRequeueException(
                    "Only failed notifications can be requeued");
        }

        notification.setAttemptCount(0);
        notification.setSentAt(null);
        Notification queuedNotification = statusHistoryService.transition(
                notification,
                NotificationStatus.QUEUED,
                "Manually requeued from the dead-letter administration endpoint");
        notificationPublisher.publishNotification(queuedNotification);
        notificationMetrics.requeued(queuedNotification.getChannel());

        deadLetterRecord.setRequeuedAt(OffsetDateTime.now());
        deadLetterRecordRepository.save(deadLetterRecord);

        return mapping.NotificationtoNotificationResponseDTO(queuedNotification);
    }
}
