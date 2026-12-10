package com.amazon.mvp.repository;

import com.amazon.mvp.entity.TwoFactorChallenge;
import java.util.Optional;
import java.util.List;
import java.time.LocalDateTime;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

/**
 * Spring Data JPA repository for TwoFactorChallenge entities.
 */
public interface TwoFactorChallengeRepository extends JpaRepository<TwoFactorChallenge, String> {

    /** Selects expired challenge IDs in bounded order for scheduled credential cleanup. */
    @Query("SELECT c.id FROM TwoFactorChallenge c WHERE c.expiresAt < :cutoff ORDER BY c.expiresAt, c.id")
    List<String> findExpiredIds(@Param("cutoff") LocalDateTime cutoff, Pageable pageable);

    /**
     * Locks a challenge while validating an OTP or issuing a replacement OTP.
     *
     * @param id challenge identifier
     * @return locked challenge when present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM TwoFactorChallenge c WHERE c.id = :id")
    Optional<TwoFactorChallenge> findByIdForUpdate(@Param("id") String id);
}
