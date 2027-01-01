package learning.notification_service.mapping.ResponseDTO;

import learning.notification_service.model.NotificationStatus;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
public class NotificationStatusHistoryResponseDTO {
    private UUID id;
    private NotificationStatus previousStatus;
    private NotificationStatus newStatus;
    private String reason;
    private OffsetDateTime changedAt;
}
