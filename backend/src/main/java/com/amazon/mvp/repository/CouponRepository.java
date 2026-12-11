package com.amazon.mvp.repository;

import com.amazon.mvp.entity.Coupon;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link Coupon} entities.
 */
public interface CouponRepository extends JpaRepository<Coupon, Long> {

    /**
     * Checks whether a coupon code already exists, ignoring case.
     *
     * @param code coupon code
     * @return true if a matching coupon exists
     */
    boolean existsByCodeIgnoreCase(String code);

    /**
     * Finds a coupon by code without locking (for read-only quote previews).
     *
     * @param code coupon code
     * @return optional matching coupon
     */
    Optional<Coupon> findByCodeIgnoreCase(String code);

    /**
     * Locks a coupon row for atomic redemption count updates during order placement.
     *
     * @param code coupon code
     * @return locked coupon if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Coupon c WHERE LOWER(c.code) = LOWER(:code)")
    Optional<Coupon> findByCodeIgnoreCaseForUpdate(@Param("code") String code);

    /**
     * Lists paginated coupons ordered newest first.
     *
     * @param pageable pagination parameters
     * @return page of coupons
     */
    Page<Coupon> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);
}
