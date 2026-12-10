package com.amazon.mvp.repository;

import com.amazon.mvp.entity.OrderTimeline;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link OrderTimeline} lifecycle audit entries.
 */
public interface OrderTimelineRepository extends JpaRepository<OrderTimeline, Long> {

    /**
     * Lists all timeline entries for an order in chronological order.
     *
     * @param orderId order identifier
     * @return ordered list of timeline entries
     */
    List<OrderTimeline> findByOrderIdOrderByChangedAtAscIdAsc(Long orderId);
}
