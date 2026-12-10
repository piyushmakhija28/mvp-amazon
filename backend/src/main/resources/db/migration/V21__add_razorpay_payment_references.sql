ALTER TABLE payment_transactions ADD COLUMN provider_order_id VARCHAR(64);
ALTER TABLE payment_transactions ADD COLUMN provider_payment_id VARCHAR(64);

ALTER TABLE payment_transactions ADD CONSTRAINT uq_payment_provider_order UNIQUE (provider_order_id);
ALTER TABLE payment_transactions ADD CONSTRAINT uq_payment_provider_payment UNIQUE (provider_payment_id);

CREATE TABLE razorpay_webhook_events (
    event_id VARCHAR(128) PRIMARY KEY,
    event_type VARCHAR(64) NOT NULL,
    received_at TIMESTAMP NOT NULL,
    processed_at TIMESTAMP
);

CREATE INDEX idx_payment_provider_order ON payment_transactions(provider_order_id);
