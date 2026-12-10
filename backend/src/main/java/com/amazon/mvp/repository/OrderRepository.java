package com.amazon.mvp.repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.enums.OrderStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

/**
 * Spring Data JPA repository for Order entities and administrative aggregations.
 */
public interface OrderRepository extends JpaRepository<Order, Long> {

    /**
     * Aggregates ordered quantities for multiple orders for paginated summary mapping.
     *
     * @param orderIds page order identifiers
     * @return order ID and summed item quantity rows
     */
    @Query("SELECT o.id AS orderId, COALESCE(SUM(oi.quantity), 0) AS itemCount, o.user.fullName AS customerName "
            + "FROM Order o LEFT JOIN o.items oi WHERE o.id IN :orderIds GROUP BY o.id, o.user.fullName")
    List<OrderItemQuantityView> sumItemQuantitiesByOrderIds(@Param("orderIds") Collection<Long> orderIds);

    /** Finds the first line-item snapshot for each order in a bounded page, without fetching item entities. */
    @Query("SELECT oi.order.id AS orderId, oi.productTitle AS primaryItemTitle, oi.imageUrl AS primaryItemImageUrl "
            + "FROM OrderItem oi WHERE oi.order.id IN :orderIds AND oi.id = "
            + "(SELECT MIN(firstItem.id) FROM OrderItem firstItem WHERE firstItem.order.id = oi.order.id)")
    List<OrderSummaryPrimaryItemView> findPrimaryItemsByOrderIds(@Param("orderIds") Collection<Long> orderIds);

    /**
     * Finds paginated orders belonging to a specific user ordered by creation time descending.
     *
     * @param userId   owner user identifier
     * @param pageable pagination specification
     * @return page of user orders
     */
    Page<Order> findByUserIdOrderByCreatedAtDescIdDesc(Long userId, Pageable pageable);

    /** Returns whether the customer has a qualifying order containing the given product. */
    @Query("SELECT CASE WHEN COUNT(oi) > 0 THEN true ELSE false END FROM OrderItem oi "
            + "WHERE oi.order.user.id = :userId AND oi.order.status IN :statuses AND oi.product.id = :productId")
    boolean existsPurchaseForReview(
            @Param("userId") Long userId,
            @Param("productId") Long productId,
            @Param("statuses") Collection<OrderStatus> statuses);

    /**
     * Finds an order by identifier with its line items and products eagerly fetched.
     *
     * @param id order identifier
     * @return matching order if present
     */
    @Override
    @EntityGraph(attributePaths = {"items", "items.product"})
    Optional<Order> findById(Long id);

    /**
     * Finds an order by identifier and owner user identifier.
     *
     * @param id     order identifier
     * @param userId owner user identifier
     * @return matching order if present
     */
    @EntityGraph(attributePaths = {"items", "items.product"})
    Optional<Order> findByIdAndUserId(Long id, Long userId);

    /**
     * Locks an order while a payment changes its state or inventory.
     *
     * @param id order identifier
     * @return locked order if present
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    /**
     * Locks an order owned by a customer while a customer cancellation mutates its state or inventory.
     *
     * @param id order identifier
     * @param userId owner identifier
     * @return locked order when it belongs to the requested owner
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id AND o.user.id = :userId")
    Optional<Order> findByIdAndUserIdForUpdate(@Param("id") Long id, @Param("userId") Long userId);

    /**
     * Finds paginated orders filtered by status ordered by creation time descending.
     *
     * @param status   order status filter
     * @param pageable pagination specification
     * @return page of matching orders
     */
    Page<Order> findByStatusOrderByCreatedAtDescIdDesc(OrderStatus status, Pageable pageable);

    /**
     * Finds all orders ordered by creation time descending.
     *
     * @param pageable pagination specification
     * @return page of all orders
     */
    Page<Order> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    /**
     * Counts orders matching any of the supplied statuses.
     *
     * @param statuses collection of order statuses
     * @return matching order count
     */
    long countByStatusIn(Collection<OrderStatus> statuses);

    /**
     * Sums grand totals across all orders matching any of the supplied statuses.
     *
     * @param statuses collection of revenue-eligible statuses
     * @return aggregate revenue amount
     */
    @Query("SELECT COALESCE(SUM(o.grandTotal), 0) FROM Order o WHERE o.status IN :statuses")
    BigDecimal sumGrandTotalByStatusIn(@Param("statuses") Collection<OrderStatus> statuses);

    /** Counts placed orders in a half-open period; cancelled orders remain visible as placed demand. */
    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(LocalDateTime start, LocalDateTime end);

    /** Counts distinct customers with paid or fulfillment-stage orders in a half-open period. */
    @Query("SELECT COUNT(DISTINCT o.user.id) FROM Order o WHERE o.createdAt >= :start AND o.createdAt < :end "
            + "AND o.status IN :statuses")
    long countActiveCustomers(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end,
            @Param("statuses") Collection<OrderStatus> statuses);

    /** Aggregates all placed orders by date without loading entity rows. */
    @Query(value = "SELECT CAST(created_at AS DATE) AS bucket_date, COUNT(*) AS order_count FROM orders "
            + "WHERE created_at >= :start AND created_at < :end GROUP BY CAST(created_at AS DATE)",
            nativeQuery = true)
    List<Object[]> aggregateOrderCountsByDate(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** Aggregates order status counts for the requested period. */
    @Query("SELECT o.status AS status, COUNT(o) AS count FROM Order o WHERE o.createdAt >= :start "
            + "AND o.createdAt < :end GROUP BY o.status")
    List<OrderStatusCountView> aggregateStatusCounts(@Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end);
}
