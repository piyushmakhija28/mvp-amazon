package com.amazon.mvp.repository;

import com.amazon.mvp.entity.Product;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for Product entities with dynamic specification filtering.
 */
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    /** Related active products in the same category, ranked by rating and review count. */
    @Query("SELECT p FROM Product p JOIN FETCH p.category WHERE p.active = true "
            + "AND p.category.id = :categoryId AND p.id <> :productId "
            + "ORDER BY p.averageRating DESC, p.reviewCount DESC, p.id ASC")
    List<Product> findRelated(@Param("categoryId") Long categoryId, @Param("productId") Long productId, Pageable pageable);

    /** Locks a product row so concurrent review writes serialize rating aggregate updates. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    /**
     * Returns active product counts grouped by category for category list mapping.
     *
     * @return rows with category identifier and active product count
     */
    @Query("SELECT p.category.id, COUNT(p) FROM Product p WHERE p.active = true GROUP BY p.category.id")
    List<Object[]> countActiveProductsByCategory();

    /**
     * Checks whether any product references the specified category.
     *
     * @param categoryId category identifier
     * @return true if at least one product belongs to the category
     */
    boolean existsByCategoryId(Long categoryId);

    /**
     * Finds active products matching autocomplete text in title, brand, description, or category.
     *
     * @param query normalized search text
     * @param pageable result limit
     * @return matching products ordered by title and identifier
     */
    @Query("SELECT p FROM Product p JOIN FETCH p.category c WHERE p.active = true AND "
            + "(LOWER(p.title) LIKE LOWER(CONCAT('%', :query, '%')) ESCAPE '!' "
            + "OR LOWER(COALESCE(p.brand, '')) LIKE LOWER(CONCAT('%', :query, '%')) ESCAPE '!' "
            + "OR LOWER(p.description) LIKE LOWER(CONCAT('%', :query, '%')) ESCAPE '!' "
            + "OR LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%')) ESCAPE '!') ORDER BY p.title, p.id")
    List<Product> suggestByText(@Param("query") String query, Pageable pageable);

    /**
     * Finds paginated products matching the specification with category eagerly fetched.
     *
     * @param spec     filter specification
     * @param pageable pagination specification
     * @return page of matching products
     */
    @Override
    @EntityGraph(attributePaths = {"category"})
    Page<Product> findAll(Specification<Product> spec, Pageable pageable);

    /**
     * Finds a product by identifier with category eagerly fetched.
     *
     * @param id product identifier
     * @return matching product if present
     */
    @Override
    @EntityGraph(attributePaths = {"category"})
    Optional<Product> findById(Long id);

    /** Atomically reserves available on-hand inventory for an unpaid order. */
    @Modifying
    @Query("UPDATE Product p SET p.reservedQuantity = p.reservedQuantity + :quantity, "
            + "p.version = p.version + 1, p.updatedAt = CURRENT_TIMESTAMP "
            + "WHERE p.id = :productId AND p.active = true "
            + "AND p.stockQuantity - p.reservedQuantity >= :quantity")
    int reserveStockIfAvailable(@Param("productId") Long productId, @Param("quantity") int quantity);

    /** Releases an active inventory hold without changing physical on-hand stock. */
    @Modifying
    @Query("UPDATE Product p SET p.reservedQuantity = p.reservedQuantity - :quantity, "
            + "p.version = p.version + 1, p.updatedAt = CURRENT_TIMESTAMP "
            + "WHERE p.id = :productId AND p.reservedQuantity >= :quantity")
    int releaseReservedStock(@Param("productId") Long productId, @Param("quantity") int quantity);

    /** Consumes a valid hold exactly once when an order is settled. */
    @Modifying
    @Query("UPDATE Product p SET p.stockQuantity = p.stockQuantity - :quantity, "
            + "p.reservedQuantity = p.reservedQuantity - :quantity, "
            + "p.version = p.version + 1, p.updatedAt = CURRENT_TIMESTAMP "
            + "WHERE p.id = :productId AND p.stockQuantity >= :quantity "
            + "AND p.reservedQuantity >= :quantity")
    int consumeReservedStock(@Param("productId") Long productId, @Param("quantity") int quantity);

    /**
     * Atomically restores product stock quantity upon order cancellation.
     *
     * @param productId product identifier
     * @param quantity  quantity to restore
     * @return number of rows updated
     */
    @Modifying
    @Query("UPDATE Product p SET p.stockQuantity = p.stockQuantity + :quantity, "
            + "p.version = p.version + 1, p.updatedAt = CURRENT_TIMESTAMP WHERE p.id = :productId")
    int incrementStock(@Param("productId") Long productId, @Param("quantity") int quantity);

    /**
     * Checks whether a product with the given SKU already exists.
     *
     * @param sku unique product SKU
     * @return true if SKU exists
     */
    boolean existsBySkuIgnoreCase(String sku);

    /** Finds a product by its unique SKU, ignoring case. */
    Optional<Product> findBySkuIgnoreCase(String sku);

    /**
     * Counts active products belonging to a specific category.
     *
     * @param categoryId category identifier
     * @return count of active products
     */
    long countByCategoryIdAndActiveTrue(Long categoryId);

    /**
     * Counts all active products.
     *
     * @return active product count
     */
    long countByActiveTrue();

    /**
     * Counts active products whose stock quantity is at or below the threshold.
     *
     * @param threshold stock threshold
     * @return low-stock product count
     */
    @Query("SELECT COUNT(p) FROM Product p WHERE p.active = true "
            + "AND p.stockQuantity - p.reservedQuantity <= :threshold")
    long countActiveProductsWithAvailableStockAtMost(@Param("threshold") int threshold);

    /** Returns the most urgent active low-stock products first with category loaded for dashboard cards. */
    @EntityGraph(attributePaths = "category")
    @Query("SELECT p FROM Product p WHERE p.active = true "
            + "AND p.stockQuantity - p.reservedQuantity <= :threshold "
            + "ORDER BY p.stockQuantity - p.reservedQuantity, p.id")
    List<Product> findActiveLowStockProducts(
            @Param("threshold") int threshold, Pageable pageable);
}
