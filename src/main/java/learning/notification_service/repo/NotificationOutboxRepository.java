package learning.notification_service.repo;

import learning.notification_service.model.NotificationOutboxEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationOutboxRepository extends JpaRepository<NotificationOutboxEntry, UUID> {
    List<NotificationOutboxEntry> findTop100ByPublishedAtIsNullOrderByCreatedAtAsc();
}
