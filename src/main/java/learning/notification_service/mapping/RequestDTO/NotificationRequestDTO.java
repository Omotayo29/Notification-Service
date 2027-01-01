package learning.notification_service.mapping.RequestDTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import learning.notification_service.model.NotificationChannel;
import lombok.Data;

import java.util.Map;
import java.util.UUID;

@Data
public class NotificationRequestDTO {
    @NotBlank
    private String recipient;
    private String message;
    @NotNull
    private NotificationChannel channel;
    private UUID templateId;
    private Map<String, String> variables = Map.of();
}
