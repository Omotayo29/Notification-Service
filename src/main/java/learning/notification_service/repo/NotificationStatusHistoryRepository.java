package learning.notification_service.repo;

import learning.notification_service.model.NotificationStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationStatusHistoryRepository extends JpaRepository<NotificationStatusHistory, UUID> {
    List<NotificationStatusHistory> findByNotificationIdOrderByChangedAtAsc(UUID notificationId);
}
