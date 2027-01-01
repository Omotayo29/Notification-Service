package learning.notification_service.messaging;

import learning.notification_service.config.RabbitConfiguration;
import learning.notification_service.model.DeadLetterRecord;
import learning.notification_service.repo.DeadLetterRecordRepository;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
public class DeadLetterRecorder {
    private final DeadLetterRecordRepository deadLetterRecordRepository;

    public DeadLetterRecorder(DeadLetterRecordRepository deadLetterRecordRepository) {
        this.deadLetterRecordRepository = deadLetterRecordRepository;
    }

    @RabbitListener(queues = RabbitConfiguration.EMAIL_DEAD_LETTER_QUEUE)
    public void recordDeadLetter(
            String notificationId,
            @Header(name = "x-dead-letter-reason", required = false) String failureReason,
            @Header(name = RabbitConfiguration.EMAIL_ATTEMPT_HEADER, required = false) Integer attemptCount) {
        DeadLetterRecord record = new DeadLetterRecord();
        record.setNotificationId(notificationId);
        record.setFailureReason(failureReason == null ? "Unspecified failure" : failureReason);
        record.setAttemptCount(attemptCount == null ? 0 : attemptCount);
        deadLetterRecordRepository.save(record);
    }
}
