package learning.notification_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class NotificationTemplateConflictException extends RuntimeException {
    public NotificationTemplateConflictException(String message) {
        super(message);
    }
}
