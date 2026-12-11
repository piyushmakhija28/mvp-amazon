package com.amazon.mvp.service.impl;

import com.amazon.mvp.repository.PasswordResetTokenRepository;
import com.amazon.mvp.repository.RefreshTokenRepository;
import com.amazon.mvp.repository.TwoFactorChallengeRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Bounded retention cleanup for expired OTP challenges and old refresh-token records. */
@Service
public class AuthCredentialCleanupService {

    private static final int BATCH_SIZE = 500;
    private static final int REFRESH_REPLAY_RETENTION_DAYS = 30;

    private final TwoFactorChallengeRepository challengeRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;

    AuthCredentialCleanupService(
            TwoFactorChallengeRepository challengeRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository) {
        this.challengeRepository = challengeRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
    }

    /**
     * Purges expired 2FA challenges, stale refresh tokens, and expired/consumed password reset tokens.
     *
     * @param now current reference timestamp
     * @return total number of purged credential records
     */
    @Transactional
    public int cleanupExpiredCredentials(LocalDateTime now) {
        List<String> expiredChallenges = challengeRepository.findExpiredIds(now, PageRequest.of(0, BATCH_SIZE));
        List<Long> oldRefreshTokens = refreshTokenRepository.findExpiredIds(
                now.minusDays(REFRESH_REPLAY_RETENTION_DAYS), PageRequest.of(0, BATCH_SIZE));
        List<Long> staleResetTokens = passwordResetTokenRepository.findExpiredOrConsumedIds(
                now.minusDays(1), PageRequest.of(0, BATCH_SIZE));
        challengeRepository.deleteAllByIdInBatch(expiredChallenges);
        refreshTokenRepository.deleteAllByIdInBatch(oldRefreshTokens);
        passwordResetTokenRepository.deleteAllByIdInBatch(staleResetTokens);
        return expiredChallenges.size() + oldRefreshTokens.size() + staleResetTokens.size();
    }
}
