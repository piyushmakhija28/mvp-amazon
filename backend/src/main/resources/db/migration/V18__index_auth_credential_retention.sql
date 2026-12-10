CREATE INDEX idx_two_factor_challenges_expires_at ON two_factor_challenges(expires_at, id);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens(expires_at, id);
