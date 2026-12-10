package com.amazon.mvp.repository;

import java.util.Optional;
import java.util.Collection;
import java.util.List;
import java.time.LocalDateTime;
import com.amazon.mvp.entity.PaymentTransaction;
import com.amazon.mvp.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import org.springframework.data.domain.Pageable;

/**
 * Spring Data JPA repository for PaymentTransaction entities.
 */
public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    /** Sums successfully captured online payments and COD collections recorded by an administrator. */
    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM PaymentTransaction p WHERE p.status IN "
            + "(com.amazon.mvp.enums.PaymentStatus.SUCCEEDED, com.amazon.mvp.enums.PaymentStatus.COLLECTED)")
    BigDecimal sumCapturedPayments();

    /** Sums only captured payments and recorded COD collections processed during the given half-open period. */
    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM PaymentTransaction p WHERE p.status IN "
            + "(com.amazon.mvp.enums.PaymentStatus.SUCCEEDED, com.amazon.mvp.enums.PaymentStatus.COLLECTED) "
            + "AND p.processedAt >= :start AND p.processedAt < :end")
    BigDecimal sumCapturedPaymentsBetween(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** Groups captured revenue by processing date using a portable SQL date cast (H2/PostgreSQL). */
    @Query(value = "SELECT CAST(processed_at AS DATE) AS bucket_date, COALESCE(SUM(amount), 0) AS revenue "
            + "FROM payment_transactions WHERE status IN ('SUCCEEDED', 'COLLECTED') AND processed_at >= :start "
            + "AND processed_at < :end GROUP BY CAST(processed_at AS DATE)", nativeQuery = true)
    List<Object[]> aggregateCapturedRevenueByDate(@Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);

    /** Top selling order-item snapshots by product for qualifying paid/fulfillment orders. */
    @Query("SELECT p.id AS productId, p.sku AS sku, p.title AS title, "
            + "p.category.name AS categoryName, p.imageUrl AS imageUrl, "
            + "SUM(oi.quantity) AS unitsSold, SUM(oi.lineTotal) AS revenue "
            + "FROM OrderItem oi JOIN oi.product p WHERE oi.order.createdAt >= :start AND oi.order.createdAt < :end "
            + "AND oi.order.status IN :statuses GROUP BY p.id, p.sku, p.title, p.category.name, p.imageUrl "
            + "ORDER BY SUM(oi.quantity) DESC, SUM(oi.lineTotal) DESC, p.id ASC")
    List<TopSellingProductView> findTopSellingProducts(@Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end, @Param("statuses") Collection<com.amazon.mvp.enums.OrderStatus> statuses,
            Pageable pageable);

    /** Returns each order's newest payment attempt for a paged order summary, newest first. */
    @Query("SELECT p.order.id AS orderId, p.paymentMethod AS paymentMethod, p.status AS paymentStatus "
            + "FROM PaymentTransaction p WHERE p.order.id IN :orderIds ORDER BY p.createdAt DESC, p.id DESC")
    List<OrderPaymentSummaryView> findOrderPaymentSummaries(@Param("orderIds") Collection<Long> orderIds);

    /**
     * Finds a payment transaction by its public transaction identifier.
     *
     * @param transactionId public transaction identifier
     * @return matching transaction if present
     */
    Optional<PaymentTransaction> findByTransactionId(String transactionId);

    /** Reads only the owning order ID without placing a stale payment entity in the persistence context. */
    @Query("SELECT p.order.id FROM PaymentTransaction p WHERE p.transactionId = :transactionId")
    Optional<Long> findOrderIdByTransactionId(@Param("transactionId") String transactionId);

    /** Resolves a locally persisted order reference from a provider order; the provider ID is never trusted alone. */
    @Query("SELECT p.order.id FROM PaymentTransaction p WHERE p.providerOrderId = :providerOrderId")
    Optional<Long> findOrderIdByProviderOrderId(@Param("providerOrderId") String providerOrderId);

    /** Resolves the local order for a provider payment reference from an authenticated webhook. */
    @Query("SELECT p.order.id FROM PaymentTransaction p WHERE p.providerPaymentId = :providerPaymentId")
    Optional<Long> findOrderIdByProviderPaymentId(@Param("providerPaymentId") String providerPaymentId);

    @Query("SELECT p.order.id FROM PaymentTransaction p WHERE p.providerRefundId = :providerRefundId")
    Optional<Long> findOrderIdByProviderRefundId(@Param("providerRefundId") String providerRefundId);

    /**
     * Locks a payment transaction while processing a state-changing payment operation.
     *
     * @param transactionId public transaction identifier
     * @return locked transaction if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PaymentTransaction p WHERE p.transactionId = :transactionId")
    Optional<PaymentTransaction> findByTransactionIdForUpdate(@Param("transactionId") String transactionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PaymentTransaction p WHERE p.id = :id")
    Optional<PaymentTransaction> findByIdForUpdate(@Param("id") Long id);

    /** Locks a payment by provider order after the owning commerce order has been locked. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PaymentTransaction p WHERE p.providerOrderId = :providerOrderId")
    Optional<PaymentTransaction> findByProviderOrderIdForUpdate(@Param("providerOrderId") String providerOrderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PaymentTransaction p WHERE p.providerRefundId = :providerRefundId")
    Optional<PaymentTransaction> findByProviderRefundIdForUpdate(@Param("providerRefundId") String providerRefundId);

    /** Locks a bounded batch of due, unsubmitted refunds; leases allow recovery after a process crash. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p FROM PaymentTransaction p
            WHERE p.status = :status AND p.providerPaymentId IS NOT NULL AND p.providerRefundId IS NULL
                AND p.refundAttemptCount < :maxAttempts
                AND p.refundNextAttemptAt <= :now
                AND (p.refundLeaseUntil IS NULL OR p.refundLeaseUntil <= :now)
            ORDER BY p.refundNextAttemptAt, p.id
            """)
    List<PaymentTransaction> findDueRefundDispatchesForUpdate(
            @Param("status") PaymentStatus status,
            @Param("maxAttempts") int maxAttempts,
            @Param("now") LocalDateTime now,
            Pageable pageable);

    /** Locks exhausted refunds whose last worker lease expired so they can be surfaced for manual reconciliation. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p FROM PaymentTransaction p
            WHERE p.status = :status AND p.providerPaymentId IS NOT NULL AND p.providerRefundId IS NULL
                AND p.refundAttemptCount >= :maxAttempts
                AND (p.refundLeaseUntil IS NULL OR p.refundLeaseUntil <= :now)
            ORDER BY p.refundNextAttemptAt, p.id
            """)
    List<PaymentTransaction> findExhaustedRefundDispatchesForUpdate(
            @Param("status") PaymentStatus status,
            @Param("maxAttempts") int maxAttempts,
            @Param("now") LocalDateTime now,
            Pageable pageable);

    @Query("""
            SELECT p.id AS id, p.transactionId AS transactionId, p.providerPaymentId AS providerPaymentId,
                p.amount AS amount, p.currency AS currency
            FROM PaymentTransaction p WHERE p.id = :id AND p.status = :status
                AND p.providerRefundId IS NULL
            """)
    Optional<RefundDispatchView> findRefundDispatchById(
            @Param("id") Long id, @Param("status") PaymentStatus status);

    /**
     * Finds a payment transaction by its client-supplied idempotency key.
     *
     * @param idempotencyKey idempotency key
     * @return matching transaction if present
     */
    Optional<PaymentTransaction> findByIdempotencyKey(String idempotencyKey);

    long countByStatusAndProviderPaymentIdIsNotNullAndProviderRefundIdIsNull(PaymentStatus status);

    Optional<PaymentTransaction> findFirstByStatusAndProviderPaymentIdIsNotNullAndProviderRefundIdIsNullOrderByCreatedAtAsc(
            PaymentStatus status);

    long countByStatus(PaymentStatus status);

    /** Locks non-terminal payments for an order while the owning order is already locked. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PaymentTransaction p WHERE p.order.id = :orderId AND p.status IN :statuses")
    List<PaymentTransaction> findByOrderIdAndStatusInForUpdate(
            @Param("orderId") Long orderId,
            @Param("statuses") Collection<PaymentStatus> statuses);
}
