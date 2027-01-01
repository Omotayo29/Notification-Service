package learning.notification_service.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class DeadLetterRecordNotFoundException extends RuntimeException {
    public DeadLetterRecordNotFoundException(String message) {
        super(message);
    }
}
