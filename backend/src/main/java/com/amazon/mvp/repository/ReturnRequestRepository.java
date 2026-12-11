package com.amazon.mvp.repository;

import com.amazon.mvp.entity.ReturnRequest;
import com.amazon.mvp.enums.ReturnStatus;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link ReturnRequest} entities.
 */
public interface ReturnRequestRepository extends JpaRepository<ReturnRequest, Long> {

    /**
     * Locks a return request with items and order eagerly fetched for state transitions.
     *
     * @param id return request identifier
     * @return locked return request if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ReturnRequest r JOIN FETCH r.order JOIN FETCH r.user WHERE r.id = :id")
    Optional<ReturnRequest> findByIdForUpdate(@Param("id") Long id);

    /**
     * Lists paginated return requests owned by a specific customer ordered newest first.
     *
     * @param userId   owner user identifier
     * @param pageable pagination specification
     * @return page of return requests
     */
    Page<ReturnRequest> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    /**
     * Lists all paginated return requests ordered newest first.
     *
     * @param pageable pagination specification
     * @return page of return requests
     */
    Page<ReturnRequest> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    /**
     * Lists paginated return requests filtered by status ordered newest first.
     *
     * @param status   return lifecycle status
     * @param pageable pagination specification
     * @return page of matching return requests
     */
    Page<ReturnRequest> findByStatusOrderByCreatedAtDescIdDesc(ReturnStatus status, Pageable pageable);

    /**
     * Sums quantities already requested or completed for an order line item, excluding declined/cancelled returns.
     *
     * @param orderItemId order item identifier
     * @return cumulative active/completed returned quantity
     */
    @Query("SELECT COALESCE(SUM(ri.quantity), 0) FROM ReturnRequestItem ri "
            + "WHERE ri.orderItem.id = :orderItemId "
            + "AND ri.returnRequest.status NOT IN (com.amazon.mvp.enums.ReturnStatus.DECLINED, com.amazon.mvp.enums.ReturnStatus.CANCELLED)")
    int sumActiveReturnedQuantityByOrderItemId(@Param("orderItemId") Long orderItemId);

    /**
     * Sums cumulative refund amounts across non-declined, non-cancelled refund requests for an order.
     *
     * @param orderId order identifier
     * @return cumulative committed refund amount
     */
    @Query("SELECT COALESCE(SUM(r.refundAmount), 0) FROM ReturnRequest r "
            + "WHERE r.order.id = :orderId AND r.returnType = com.amazon.mvp.enums.ReturnType.REFUND "
            + "AND r.status NOT IN (com.amazon.mvp.enums.ReturnStatus.DECLINED, com.amazon.mvp.enums.ReturnStatus.CANCELLED)")
    BigDecimal sumCommittedRefundAmountByOrderId(@Param("orderId") Long orderId);
}
