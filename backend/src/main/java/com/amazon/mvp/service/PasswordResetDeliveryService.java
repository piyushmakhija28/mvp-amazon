package com.amazon.mvp.service;

import java.time.LocalDateTime;

/**
 * Delivers a one-time password reset token to a verified account email address.
 */
public interface PasswordResetDeliveryService {

    /**
     * Dispatches a password reset token to the specified recipient.
     *
     * @param recipientEmail destination email address
     * @param rawToken       high-entropy opaque reset token
     * @param expiresAt      token expiration timestamp
     */
    void sendPasswordResetToken(String recipientEmail, String rawToken, LocalDateTime expiresAt);
}
