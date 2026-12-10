ALTER TABLE payment_transactions ADD COLUMN provider_refund_id VARCHAR(64);
ALTER TABLE payment_transactions ADD CONSTRAINT uq_payment_provider_refund UNIQUE (provider_refund_id);
CREATE INDEX idx_payment_provider_refund ON payment_transactions(provider_refund_id);
