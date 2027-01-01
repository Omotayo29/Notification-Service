package learning.notification_service.repo;

import learning.notification_service.model.NotificationIdempotencyKey;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationIdempotencyKeyRepository
        extends JpaRepository<NotificationIdempotencyKey, String> {
    @Modifying
    @Query(value = """
            INSERT INTO notification_idempotency_keys (idempotency_key, payload_hash)
            VALUES (:key, :payloadHash)
            ON CONFLICT (idempotency_key) DO NOTHING
            """, nativeQuery = true)
    int reserve(@Param("key") String key, @Param("payloadHash") String payloadHash);
}
