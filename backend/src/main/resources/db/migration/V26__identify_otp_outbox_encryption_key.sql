ALTER TABLE otp_delivery_outbox
    ADD COLUMN encryption_key_id VARCHAR(64) NOT NULL DEFAULT 'legacy';

ALTER TABLE otp_delivery_outbox
    ADD CONSTRAINT ck_otp_outbox_encryption_key_id
    CHECK (length(trim(encryption_key_id)) BETWEEN 1 AND 64);

ALTER TABLE otp_delivery_outbox
    ALTER COLUMN encryption_key_id DROP DEFAULT;
