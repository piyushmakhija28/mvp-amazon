CREATE TABLE cart_merge_receipts (
    id VARCHAR(64) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    merge_id VARCHAR(36) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cart_merge_receipt_user FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_cart_merge_user_key UNIQUE (user_id, merge_id),
    CONSTRAINT ck_cart_merge_id_length CHECK (length(merge_id) = 36)
);
