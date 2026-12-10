package com.amazon.mvp.repository;

import java.util.List;
import java.util.Optional;
import com.amazon.mvp.entity.CartItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for CartItem entities.
 */
public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    /**
     * Finds all cart items belonging to a user ordered by creation time.
     *
     * @param userId user identifier
     * @return list of cart items
     */
    @EntityGraph(attributePaths = {"product"})
    List<CartItem> findByUserIdOrderByCreatedAtAsc(Long userId);

    /**
     * Finds a specific cart item for a user and product.
     *
     * @param userId    user identifier
     * @param productId product identifier
     * @return optional matching cart item
     */
    @EntityGraph(attributePaths = {"product"})
    Optional<CartItem> findByUserIdAndProductId(Long userId, Long productId);

    /**
     * Finds a cart item by its identifier and owning user identifier.
     *
     * @param id     cart item identifier
     * @param userId user identifier
     * @return optional matching cart item
     */
    @EntityGraph(attributePaths = {"product"})
    Optional<CartItem> findByIdAndUserId(Long id, Long userId);

    /**
     * Deletes all cart items belonging to a user.
     *
     * @param userId user identifier
     */
    void deleteByUserId(Long userId);
}
