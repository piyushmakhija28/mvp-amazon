ALTER TABLE payment_transactions
    ADD COLUMN refund_attempt_count INTEGER NOT NULL DEFAULT 0;

ALTER TABLE payment_transactions
    ADD COLUMN refund_next_attempt_at TIMESTAMP;

ALTER TABLE payment_transactions
    ADD COLUMN refund_lease_until TIMESTAMP;

ALTER TABLE payment_transactions
    ADD CONSTRAINT ck_payment_refund_attempt_count CHECK (refund_attempt_count >= 0);

CREATE INDEX idx_payment_refund_dispatch
    ON payment_transactions(status, refund_next_attempt_at, refund_lease_until, id);
