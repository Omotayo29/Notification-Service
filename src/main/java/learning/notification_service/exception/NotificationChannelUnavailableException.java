package learning.notification_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
public class NotificationChannelUnavailableException extends RuntimeException {
    public NotificationChannelUnavailableException(String message) {
        super(message);
    }
}
