package learning.notification_service.mapping.ResponseDTO;

import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
public class DeadLetterRecordResponseDTO {
    private UUID id;
    private String notificationId;
    private String failureReason;
    private int attemptCount;
    private OffsetDateTime deadLetteredAt;
}
