package learning.notification_service.mapping.ResponseDTO;

import learning.notification_service.model.NotificationStatus;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
public class NotificationResponseDTO {
    private UUID id;
    private NotificationStatus status;
    private OffsetDateTime createdAt;
    private int attemptCount;
}
