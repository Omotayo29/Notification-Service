package learning.notification_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_IMPLEMENTED)
public class UnsupportedNotificationChannelException extends RuntimeException {
    public UnsupportedNotificationChannelException(String message) {
        super(message);
    }
}
