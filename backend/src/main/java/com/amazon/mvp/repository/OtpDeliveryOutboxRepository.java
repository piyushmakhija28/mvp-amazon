package com.amazon.mvp.repository;

import com.amazon.mvp.entity.OtpDeliveryOutbox;
import com.amazon.mvp.enums.OtpDeliveryStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence and bounded claiming operations for encrypted OTP mail jobs. */
public interface OtpDeliveryOutboxRepository extends JpaRepository<OtpDeliveryOutbox, String> {

    long countByStatus(OtpDeliveryStatus status);

    Optional<OtpDeliveryOutbox> findFirstByStatusInOrderByCreatedAtAsc(Collection<OtpDeliveryStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT o FROM OtpDeliveryOutbox o
            WHERE ((o.status = :pending AND o.nextAttemptAt <= :now)
                OR (o.status = :processing AND o.leaseUntil <= :now))
                AND o.expiresAt > :now
            ORDER BY o.nextAttemptAt, o.createdAt, o.id
            """)
    List<OtpDeliveryOutbox> findDueForUpdate(
            @Param("pending") OtpDeliveryStatus pending,
            @Param("processing") OtpDeliveryStatus processing,
            @Param("now") LocalDateTime now,
            Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM OtpDeliveryOutbox o WHERE o.id = :id")
    Optional<OtpDeliveryOutbox> findByIdForUpdate(@Param("id") String id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT o FROM OtpDeliveryOutbox o
            WHERE o.status IN :statuses AND o.expiresAt <= :now
            ORDER BY o.expiresAt, o.id
            """)
    List<OtpDeliveryOutbox> findExpiredForUpdate(
            @Param("statuses") Collection<OtpDeliveryStatus> statuses,
            @Param("now") LocalDateTime now,
            Pageable pageable);

    @Query("""
            SELECT o.id FROM OtpDeliveryOutbox o
            WHERE o.status IN :statuses AND o.updatedAt < :cutoff
            ORDER BY o.updatedAt, o.id
            """)
    List<String> findOldTerminalIds(
            @Param("statuses") Collection<OtpDeliveryStatus> statuses,
            @Param("cutoff") LocalDateTime cutoff,
            Pageable pageable);
}
