package com.amazon.mvp.repository;

import com.amazon.mvp.entity.CouponRedemption;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link CouponRedemption} audit records.
 */
public interface CouponRedemptionRepository extends JpaRepository<CouponRedemption, Long> {

    /**
     * Finds a coupon redemption record associated with a specific order.
     *
     * @param orderId order identifier
     * @return optional redemption record
     */
    Optional<CouponRedemption> findByOrderId(Long orderId);
}
