CREATE TABLE dead_letter_records (
    id UUID PRIMARY KEY,
    notification_id VARCHAR(64) NOT NULL,
    failure_reason VARCHAR(500) NOT NULL,
    attempt_count INTEGER NOT NULL,
    dead_lettered_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    requeued_at TIMESTAMPTZ
);

CREATE INDEX idx_dead_letter_records_unresolved
    ON dead_letter_records (dead_lettered_at)
    WHERE requeued_at IS NULL;
