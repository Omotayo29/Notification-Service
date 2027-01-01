package learning.notification_service.mapping.ResponseDTO;

import learning.notification_service.model.NotificationChannel;
import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
public class NotificationTemplateResponseDTO {
    private UUID id;
    private String name;
    private NotificationChannel channel;
    private String subject;
    private String body;
    private boolean enabled;
    private OffsetDateTime createdAt;
}
