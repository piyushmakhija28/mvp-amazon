package com.amazon.mvp.repository;

import com.amazon.mvp.entity.PasswordResetToken;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link PasswordResetToken} entities.
 */
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    /**
     * Locks an unconsumed password reset token by its SHA-256 digest to prevent concurrent replay.
     *
     * @param tokenHash SHA-256 digest of the opaque reset token
     * @return matching token if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PasswordResetToken t JOIN FETCH t.user WHERE t.tokenHash = :tokenHash")
    Optional<PasswordResetToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    /**
     * Marks all active unconsumed reset tokens for a user as consumed when issuing a new token or changing password.
     *
     * @param userId target user identifier
     * @param usedAt timestamp recorded as consumption time
     * @return number of invalidated tokens
     */
    @Modifying
    @Query("UPDATE PasswordResetToken t SET t.usedAt = :usedAt WHERE t.user.id = :userId AND t.usedAt IS NULL")
    int invalidateActiveByUserId(@Param("userId") Long userId, @Param("usedAt") LocalDateTime usedAt);

    /**
     * Selects expired or consumed token identifiers beyond the retention cutoff in bounded order.
     *
     * @param cutoff retention cutoff timestamp
     * @param pageable bounded batch size
     * @return matching token identifiers
     */
    @Query("SELECT t.id FROM PasswordResetToken t WHERE t.expiresAt < :cutoff OR (t.usedAt IS NOT NULL AND t.usedAt < :cutoff) ORDER BY t.expiresAt, t.id")
    List<Long> findExpiredOrConsumedIds(@Param("cutoff") LocalDateTime cutoff, Pageable pageable);
}
