package learning.notification_service.repo;

import learning.notification_service.model.DeadLetterRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DeadLetterRecordRepository extends JpaRepository<DeadLetterRecord, UUID> {
    List<DeadLetterRecord> findByRequeuedAtIsNullOrderByDeadLetteredAtDesc();
}
