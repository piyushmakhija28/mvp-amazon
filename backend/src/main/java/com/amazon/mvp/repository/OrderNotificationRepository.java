package com.amazon.mvp.repository;

import com.amazon.mvp.entity.OrderNotification;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for {@link OrderNotification} records.
 */
public interface OrderNotificationRepository extends JpaRepository<OrderNotification, Long> {

    /**
     * Lists paginated notifications belonging to a specific customer ordered newest first.
     *
     * @param userId   owner user identifier
     * @param pageable pagination parameters
     * @return page of OrderNotification records
     */
    @Query("SELECT n FROM OrderNotification n JOIN FETCH n.order WHERE n.user.id = :userId ORDER BY n.createdAt DESC, n.id DESC")
    Page<OrderNotification> findByUserIdOrderByCreatedAtDesc(@Param("userId") Long userId, Pageable pageable);

    /**
     * Lists all notifications emitted for a specific order.
     *
     * @param orderId target order identifier
     * @return ordered list of notifications
     */
    List<OrderNotification> findByOrderIdOrderByCreatedAtAscIdAsc(Long orderId);
}
