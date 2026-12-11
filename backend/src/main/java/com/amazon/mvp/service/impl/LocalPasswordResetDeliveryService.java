package com.amazon.mvp.service.impl;

import com.amazon.mvp.service.PasswordResetDeliveryService;
import java.time.LocalDateTime;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Default password reset delivery implementation logging dispatch metadata without exposing raw tokens.
 */
@Slf4j
@Service
public class LocalPasswordResetDeliveryService implements PasswordResetDeliveryService {

    @Override
    public void sendPasswordResetToken(String recipientEmail, String rawToken, LocalDateTime expiresAt) {
        log.info("Queued password reset delivery recipient={} expiresAt={}", recipientEmail, expiresAt);
    }
}
