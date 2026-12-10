package com.amazon.mvp.repository;

import com.amazon.mvp.entity.RefreshToken;
import java.util.Optional;
import java.util.List;
import java.time.LocalDateTime;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

/**
 * Spring Data JPA repository for RefreshToken entities.
 */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /** Selects tokens expired beyond the replay-detection retention window in bounded order. */
    @Query("SELECT r.id FROM RefreshToken r WHERE r.expiresAt < :cutoff ORDER BY r.expiresAt, r.id")
    List<Long> findExpiredIds(@Param("cutoff") LocalDateTime cutoff, Pageable pageable);

    /**
     * Finds a refresh token record by the SHA-256 digest of its opaque token.
     *
     * @param tokenHash refresh token digest
     * @return matching token record if present
     */
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * Locks a refresh token while rotating it to prevent concurrent reuse.
     *
     * @param tokenHash digest of the opaque refresh token
     * @return locked token record if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RefreshToken r WHERE r.tokenHash = :tokenHash")
    Optional<RefreshToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    /**
     * Revokes all active refresh tokens belonging to a user upon reuse detection or security reset.
     *
     * @param userId user identifier
     * @return number of revoked tokens
     */
    @Modifying
    @Query("UPDATE RefreshToken r SET r.revoked = true WHERE r.user.id = :userId AND r.revoked = false")
    int revokeAllActiveByUserId(@Param("userId") Long userId);
}
