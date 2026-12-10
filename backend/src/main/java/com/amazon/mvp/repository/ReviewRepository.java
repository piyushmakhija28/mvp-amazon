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
    @Query("SELECT r.rating, COUNT(r) FROM Review r WHERE r.product.id = :productId GROUP BY r.rating")
    List<Object[]> findRatingHistogram(@Param("productId") Long productId);

    /**
     * Calculates average rating and review count without loading review entities.
     *
     * @param productId product identifier
     * @return aggregate row with average rating and review count
     */
    @Query("SELECT AVG(r.rating), COUNT(r) FROM Review r WHERE r.product.id = :productId")
    List<Object[]> findRatingStatistics(@Param("productId") Long productId);

    /**
     * Finds paginated reviews for a given product.
     *
     * @param productId product identifier
     * @param pageable  pagination specification
     * @return page of reviews
     */
    @EntityGraph(attributePaths = "user")
    Page<Review> findByProductIdOrderByCreatedAtDescIdDesc(Long productId, Pageable pageable);

    /**
     * Checks whether a user has already submitted a review for a product.
     *
     * @param productId product identifier
     * @param userId    user identifier
     * @return true if review exists
     */
    boolean existsByProductIdAndUserId(Long productId, Long userId);
}
