package learning.notification_service.service;

import learning.notification_service.mapping.ResponseDTO.NotificationStatusHistoryResponseDTO;
import learning.notification_service.mapping.Mapping;
import learning.notification_service.exception.NotificationNotFoundException;
import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationStatus;
import learning.notification_service.model.NotificationStatusHistory;
import learning.notification_service.repo.NotificationRepository;
import learning.notification_service.repo.NotificationStatusHistoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class NotificationStatusHistoryService {
    private final NotificationRepository notificationRepository;
    private final NotificationStatusHistoryRepository historyRepository;
    private final Mapping mapping;

    public NotificationStatusHistoryService(
            NotificationRepository notificationRepository,
            NotificationStatusHistoryRepository historyRepository,
            Mapping mapping) {
        this.notificationRepository = notificationRepository;
        this.historyRepository = historyRepository;
        this.mapping = mapping;
    }

    @Transactional
    public void recordCreated(Notification notification) {
        saveHistory(notification, null, NotificationStatus.QUEUED, "Notification accepted");
    }

    @Transactional
    public Notification transition(Notification notification, NotificationStatus status, String reason) {
        NotificationStatus previousStatus = notification.getStatus();
        notification.setStatus(status);
        Notification savedNotification = notificationRepository.save(notification);
        if (previousStatus != status) {
            saveHistory(savedNotification, previousStatus, status, reason);
        }
        return savedNotification;
    }

    @Transactional(readOnly = true)
    public List<NotificationStatusHistoryResponseDTO> getHistory(UUID notificationId) {
        if (!notificationRepository.existsById(notificationId)) {
            throw new NotificationNotFoundException("Notification not found: " + notificationId);
        }
        return historyRepository.findByNotificationIdOrderByChangedAtAsc(notificationId)
                .stream()
                .map(mapping::notificationStatusHistoryToResponseDTO)
                .toList();
    }

    private void saveHistory(
            Notification notification,
            NotificationStatus previousStatus,
            NotificationStatus newStatus,
            String reason) {
        NotificationStatusHistory history = new NotificationStatusHistory();
        history.setNotificationId(notification.getId());
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setReason(reason);
        historyRepository.save(history);
    }
}
