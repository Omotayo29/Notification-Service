package learning.notification_service.mapping;

import learning.notification_service.mapping.RequestDTO.NotificationRequestDTO;
import learning.notification_service.mapping.ResponseDTO.DeadLetterRecordResponseDTO;
import learning.notification_service.mapping.ResponseDTO.NotificationStatusHistoryResponseDTO;
import learning.notification_service.mapping.ResponseDTO.NotificationTemplateResponseDTO;
import learning.notification_service.mapping.ResponseDTO.NotificationResponseDTO;
import learning.notification_service.model.DeadLetterRecord;
import learning.notification_service.model.Notification;
import learning.notification_service.model.NotificationStatusHistory;
import learning.notification_service.model.NotificationTemplate;
import org.springframework.stereotype.Component;

@Component
public class Mapping {

    public Notification NotificationRequestDTOtoNotification(NotificationRequestDTO notificationRequestDTO){
        Notification notification = new Notification();
        notification.setChannel(notificationRequestDTO.getChannel());
        notification.setMessage(notificationRequestDTO.getMessage());
        notification.setRecipient(notificationRequestDTO.getRecipient());
        return notification;
    }

    public NotificationResponseDTO NotificationtoNotificationResponseDTO(Notification notification){
        NotificationResponseDTO notificationResponseDTO = new NotificationResponseDTO();
        notificationResponseDTO.setId(notification.getId());
        notificationResponseDTO.setStatus(notification.getStatus());
        notificationResponseDTO.setCreatedAt(notification.getCreatedAt());
        notificationResponseDTO.setAttemptCount(notification.getAttemptCount());
        return notificationResponseDTO;
    }

    public NotificationTemplateResponseDTO notificationTemplateToResponseDTO(NotificationTemplate template) {
        NotificationTemplateResponseDTO response = new NotificationTemplateResponseDTO();
        response.setId(template.getId());
        response.setName(template.getName());
        response.setChannel(template.getChannel());
        response.setSubject(template.getSubject());
        response.setBody(template.getBody());
        response.setEnabled(template.isEnabled());
        response.setCreatedAt(template.getCreatedAt());
        return response;
    }

    public NotificationStatusHistoryResponseDTO notificationStatusHistoryToResponseDTO(
            NotificationStatusHistory history) {
        NotificationStatusHistoryResponseDTO response = new NotificationStatusHistoryResponseDTO();
        response.setId(history.getId());
        response.setPreviousStatus(history.getPreviousStatus());
        response.setNewStatus(history.getNewStatus());
        response.setReason(history.getReason());
        response.setChangedAt(history.getChangedAt());
        return response;
    }

    public DeadLetterRecordResponseDTO deadLetterRecordToResponseDTO(DeadLetterRecord record) {
        DeadLetterRecordResponseDTO response = new DeadLetterRecordResponseDTO();
        response.setId(record.getId());
        response.setNotificationId(record.getNotificationId());
        response.setFailureReason(record.getFailureReason());
        response.setAttemptCount(record.getAttemptCount());
        response.setDeadLetteredAt(record.getDeadLetteredAt());
        return response;
    }
}
