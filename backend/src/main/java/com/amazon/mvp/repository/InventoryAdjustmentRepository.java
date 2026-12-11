package com.amazon.mvp.repository;

import com.amazon.mvp.entity.InventoryAdjustment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link InventoryAdjustment} audit ledger entries.
 */
public interface InventoryAdjustmentRepository extends JpaRepository<InventoryAdjustment, Long> {

    /**
     * Lists all inventory adjustment entries ordered newest first.
     *
     * @param pageable pagination specification
     * @return page of inventory adjustments
     */
    @EntityGraph(attributePaths = {"product", "actor"})
    Page<InventoryAdjustment> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    /**
     * Lists inventory adjustment entries for a specific product ordered newest first.
     *
     * @param productId product identifier
     * @param pageable  pagination specification
     * @return page of inventory adjustments for the product
     */
    @EntityGraph(attributePaths = {"product", "actor"})
    Page<InventoryAdjustment> findByProductIdOrderByCreatedAtDescIdDesc(Long productId, Pageable pageable);
}
