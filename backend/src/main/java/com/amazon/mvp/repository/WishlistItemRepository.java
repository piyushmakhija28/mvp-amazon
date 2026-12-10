package com.amazon.mvp.repository;

import java.util.List;
import java.util.Optional;
import com.amazon.mvp.entity.WishlistItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for WishlistItem entities.
 */
public interface WishlistItemRepository extends JpaRepository<WishlistItem, Long> {

    /**
     * Lists all wishlist items for a user ordered from newest to oldest.
     *
     * @param userId user identifier
     * @return list of wishlist items
     */
    @EntityGraph(attributePaths = {"product", "product.category"})
    List<WishlistItem> findByUserIdOrderByCreatedAtDesc(Long userId);

    /**
     * Checks whether a product is already saved in the user's wishlist.
     *
     * @param userId    user identifier
     * @param productId product identifier
     * @return true if already wishlisted
     */
    boolean existsByUserIdAndProductId(Long userId, Long productId);

    /**
     * Finds a wishlist entry by user and product identifier.
     *
     * @param userId    user identifier
     * @param productId product identifier
     * @return optional matching wishlist item
     */
    @EntityGraph(attributePaths = {"product", "product.category"})
    Optional<WishlistItem> findByUserIdAndProductId(Long userId, Long productId);
}
