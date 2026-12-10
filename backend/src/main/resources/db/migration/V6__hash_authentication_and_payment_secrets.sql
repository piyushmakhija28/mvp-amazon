DELETE FROM refresh_tokens;
UPDATE two_factor_challenges SET consumed = TRUE, locked = TRUE;

ALTER TABLE refresh_tokens DROP COLUMN IF EXISTS token;
ALTER TABLE refresh_tokens ADD COLUMN IF NOT EXISTS token_hash VARCHAR(64);
ALTER TABLE refresh_tokens ALTER COLUMN token_hash SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_refresh_tokens_token_hash ON refresh_tokens(token_hash);

ALTER TABLE two_factor_challenges DROP COLUMN IF EXISTS otp_code;
ALTER TABLE two_factor_challenges ADD COLUMN IF NOT EXISTS otp_hash VARCHAR(100);
UPDATE two_factor_challenges SET otp_hash = 'INVALID' WHERE otp_hash IS NULL;
ALTER TABLE two_factor_challenges ALTER COLUMN otp_hash SET NOT NULL;

ALTER TABLE payment_transactions DROP COLUMN IF EXISTS otp_code;
ALTER TABLE payment_transactions ADD COLUMN IF NOT EXISTS otp_hash VARCHAR(100);
