ALTER TABLE notifications
    ADD COLUMN subject VARCHAR(200);

CREATE TABLE notification_templates (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(100) NOT NULL UNIQUE,
    channel VARCHAR(20) NOT NULL,
    subject VARCHAR(200),
    body TEXT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_notification_templates_channel
        CHECK (channel IN ('EMAIL', 'SMS'))
);

CREATE TABLE notification_status_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notification_id UUID NOT NULL REFERENCES notifications(id) ON DELETE CASCADE,
    previous_status VARCHAR(20),
    new_status VARCHAR(20) NOT NULL,
    reason VARCHAR(500),
    changed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_notification_status_history_new_status
        CHECK (new_status IN ('QUEUED', 'SENDING', 'RETRYING', 'SENT', 'FAILED'))
);

CREATE INDEX idx_notification_status_history_notification
    ON notification_status_history (notification_id, changed_at);

CREATE TABLE notification_idempotency_keys (
    idempotency_key VARCHAR(128) PRIMARY KEY,
    payload_hash VARCHAR(64) NOT NULL,
    notification_id UUID REFERENCES notifications(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
