ALTER TABLE notifications
    ADD COLUMN attempt_count INTEGER NOT NULL DEFAULT 0;

ALTER TABLE notifications
    DROP CONSTRAINT chk_notifications_status;

UPDATE notifications
SET status = 'QUEUED'
WHERE status = 'PENDING';

ALTER TABLE notifications
    ALTER COLUMN status SET DEFAULT 'QUEUED';

ALTER TABLE notifications
    ADD CONSTRAINT chk_notifications_status
        CHECK (status IN ('QUEUED', 'SENDING', 'RETRYING', 'SENT', 'FAILED'));
