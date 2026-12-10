CREATE TABLE otp_delivery_outbox (
    id VARCHAR(36) PRIMARY KEY,
    recipient VARCHAR(254) NOT NULL,
    purpose VARCHAR(32) NOT NULL,
    encrypted_code VARCHAR(128) NOT NULL,
    reference_type VARCHAR(32) NOT NULL,
    reference_id VARCHAR(64) NOT NULL,
    expected_code_hash VARCHAR(100) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    status VARCHAR(16) NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP NOT NULL,
    lease_until TIMESTAMP,
    last_failure_type VARCHAR(100),
    delivered_at TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT ck_otp_outbox_reference_type CHECK (reference_type IN ('TWO_FACTOR_CHALLENGE', 'PAYMENT_TRANSACTION')),
    CONSTRAINT ck_otp_outbox_status CHECK (status IN ('PENDING', 'PROCESSING', 'DELIVERED', 'EXPIRED', 'FAILED')),
    CONSTRAINT ck_otp_outbox_attempt_count CHECK (attempt_count BETWEEN 0 AND 5)
);

CREATE INDEX idx_otp_outbox_due ON otp_delivery_outbox(status, next_attempt_at, expires_at);
CREATE INDEX idx_otp_outbox_challenge ON otp_delivery_outbox(reference_type, reference_id, created_at);
