package com.amazon.mvp.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import com.amazon.mvp.entity.Review;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data JPA repository for Review entities.
 */
public interface ReviewRepository extends JpaRepository<Review, Long> {

    /** Resolves the parent product without materializing a potentially stale Review entity. */
    @Query("SELECT r.product.id FROM Review r WHERE r.id = :reviewId")
    Optional<Long> findProductIdById(@Param("reviewId") Long reviewId);

    /**
     * Groups product reviews by star rating for the rating distribution summary.
     *
     * @param productId product identifier
     * @return rows containing rating and review count
     */
    @Query("SELECT r.rating, COUNT(r) FROM Review r WHERE r.product.id = :productId AND r.hidden = false GROUP BY r.rating")
    List<Object[]> findRatingHistogram(@Param("productId") Long productId);

    /**
     * Calculates average rating and review count without loading review entities.
     *
     * @param productId product identifier
     * @return aggregate row with average rating and review count
     */
    @Query("SELECT AVG(r.rating), COUNT(r) FROM Review r WHERE r.product.id = :productId AND r.hidden = false")
    List<Object[]> findRatingStatistics(@Param("productId") Long productId);

    /**
     * Finds paginated visible reviews for a given product.
     *
     * @param productId product identifier
     * @param pageable  pagination specification
     * @return page of visible reviews
     */
    @EntityGraph(attributePaths = "user")
    Page<Review> findByProductIdAndHiddenFalseOrderByCreatedAtDescIdDesc(Long productId, Pageable pageable);

    /**
     * Finds paginated reviews for administrative moderation ordered newest first.
     *
     * @param pageable pagination specification
     * @return page of all reviews
     */
    @EntityGraph(attributePaths = {"user", "product"})
    Page<Review> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

    /**
     * Finds paginated reviews filtered by moderation hidden state.
     *
     * @param hidden   whether review is hidden from storefront
     * @param pageable pagination specification
     * @return page of matching reviews
     */
    @EntityGraph(attributePaths = {"user", "product"})
    Page<Review> findByHiddenOrderByCreatedAtDescIdDesc(boolean hidden, Pageable pageable);

    /**
     * Checks whether a user has already submitted a review for a product.
     *
     * @param productId product identifier
     * @param userId    user identifier
     * @return true if review exists
     */
    boolean existsByProductIdAndUserId(Long productId, Long userId);
}
