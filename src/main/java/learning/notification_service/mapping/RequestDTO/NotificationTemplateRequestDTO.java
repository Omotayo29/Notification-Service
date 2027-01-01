package learning.notification_service.mapping.RequestDTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import learning.notification_service.model.NotificationChannel;
import lombok.Data;

@Data
public class NotificationTemplateRequestDTO {
    @NotBlank
    @Size(max = 100)
    private String name;

    @NotNull
    private NotificationChannel channel;

    @Size(max = 200)
    private String subject;

    @NotBlank
    private String body;
}
