package com.amazon.mvp.service.impl;

import java.time.LocalDateTime;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Periodically purges expired OTP challenges and refresh tokens past replay-detection retention. */
@Component
class AuthCredentialCleanupTask {

    private final AuthCredentialCleanupService cleanupService;

    AuthCredentialCleanupTask(AuthCredentialCleanupService cleanupService) {
        this.cleanupService = cleanupService;
    }

    @Scheduled(fixedDelayString = "${app.auth.cleanup-interval-ms:3600000}")
    void cleanExpiredCredentials() {
        cleanupService.cleanupExpiredCredentials(LocalDateTime.now());
    }
}
