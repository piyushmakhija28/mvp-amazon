package com.amazon.mvp.repository;

import com.amazon.mvp.entity.InventoryReservation;
import com.amazon.mvp.enums.InventoryReservationStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence access for auditable order-line inventory holds. */
public interface InventoryReservationRepository extends JpaRepository<InventoryReservation, Long> {

    /** Locks active holds after the owning order has been locked. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM InventoryReservation r JOIN FETCH r.product p JOIN FETCH r.orderItem oi "
            + "WHERE r.order.id = :orderId AND r.status IN :statuses ORDER BY p.id, oi.id")
    List<InventoryReservation> findByOrderIdAndStatusInForUpdate(
            @Param("orderId") Long orderId,
            @Param("statuses") Collection<InventoryReservationStatus> statuses);

    /** Locks every reservation for a retry while the owning order is already locked. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM InventoryReservation r JOIN FETCH r.product p JOIN FETCH r.orderItem oi "
            + "WHERE r.order.id = :orderId ORDER BY p.id, oi.id")
    List<InventoryReservation> findByOrderIdForUpdate(@Param("orderId") Long orderId);

    /** Returns expired pending-order IDs in bounded batches; callers then lock each order before mutation. */
    @Query("SELECT o.id FROM Order o WHERE o.status = com.amazon.mvp.enums.OrderStatus.PAYMENT_PENDING "
            + "AND o.inventoryReservationExpiresAt <= :now ORDER BY o.inventoryReservationExpiresAt, o.id")
    List<Long> findExpiredOrderIds(@Param("now") java.time.LocalDateTime now, Pageable pageable);
}
