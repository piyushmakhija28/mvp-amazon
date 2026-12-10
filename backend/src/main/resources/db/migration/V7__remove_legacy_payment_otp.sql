-- The active payment flow uses payment_transactions. Retain the legacy table
-- for compatibility, but remove its obsolete recoverable OTP value.
ALTER TABLE payments DROP COLUMN IF EXISTS otp_code;
