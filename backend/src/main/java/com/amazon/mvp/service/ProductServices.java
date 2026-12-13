package com.amazon.mvp.service;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CategoryDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.ProductDto;
import com.amazon.mvp.dto.ProductSummaryDto;
import com.amazon.mvp.dto.ReviewDto;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.form.ReviewCreateForm;
import com.amazon.mvp.form.ReviewUpdateForm;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service contract handling public product catalog browsing, search, category listing, and customer reviews.
 */
public interface ProductServices {

    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<List<ProductSummaryDto>> relatedProducts(Long productId, int limit);

    /**
     * Searches, filters, sorts, and paginates active catalog products.
     *
     * @param query        optional keyword matching title, brand, or description
     * @param categoryId   optional category identifier filter
     * @param categorySlug optional category slug filter
     * @param minPrice     optional inclusive minimum price
     * @param maxPrice     optional inclusive maximum price
     * @param minRating    optional minimum average rating
     * @param inStockOnly  when true, excludes out-of-stock products
     * @param sortBy       sort strategy key
     * @param page         zero-based page index
     * @param size         page size
     * @return wrapped paginated ProductSummaryDto response
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<PageResponseDto<ProductSummaryDto>> listProducts(
            String query,
            Long categoryId,
            String categorySlug,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Double minRating,
            boolean inStockOnly,
            String sortBy,
            int page,
            int size);

    /** Searches catalog products with an optional minimum integer discount percentage. */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<PageResponseDto<ProductSummaryDto>> listProducts(
            String query,
            Long categoryId,
            String categorySlug,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Double minRating,
            String brand,
            Integer minDiscountPercent,
            boolean inStockOnly,
            String sortBy,
            int page,
            int size);

    /**
     * Searches active products using catalog filters including an optional brand.
     *
     * @param query search keyword
     * @param categoryId category identifier
     * @param categorySlug category slug
     * @param minPrice minimum selling price
     * @param maxPrice maximum selling price
     * @param minRating minimum average rating
     * @param brand brand filter
     * @param inStockOnly whether to require stock
     * @param sortBy sort strategy
     * @param page zero-based page index
     * @param size maximum page size
     * @return wrapped page of matching products
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<PageResponseDto<ProductSummaryDto>> listProducts(
            String query,
            Long categoryId,
            String categorySlug,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Double minRating,
            String brand,
            boolean inStockOnly,
            String sortBy,
            int page,
            int size);

    /**
     * Returns a bounded list of products matching autocomplete text.
     *
     * @param query search text
     * @return wrapped matching product summaries
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<List<ProductSummaryDto>> suggestProducts(String query);

    /**
     * Retrieves full product details by identifier.
     *
     * @param productId unique product identifier
     * @return wrapped ProductDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<ProductDto> getProductById(Long productId);

    /**
     * Lists all product categories with their active product counts.
     *
     * @return wrapped list of CategoryDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<List<CategoryDto>> listCategories();

    /**
     * Lists paginated customer reviews for a given product.
     *
     * @param productId product identifier
     * @param page      zero-based page index
     * @param size      page size
     * @return wrapped paginated ReviewDto response
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<PageResponseDto<ReviewDto>> listProductReviews(Long productId, int page, int size);

    /**
     * Submits a new product review for the currently authenticated user and updates product rating aggregates.
     *
     * @param productId product identifier
     * @param form      validated review creation payload
     * @return wrapped created ReviewDto with HTTP 201
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<ReviewDto> createReview(Long productId, ReviewCreateForm form);

    /**
     * Updates an existing review owned by the authenticated user and recalculates product ratings.
     *
     * @param reviewId review identifier
     * @param form     validated review update payload
     * @return wrapped updated ReviewDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<ReviewDto> updateReview(Long reviewId, ReviewUpdateForm form);

    /**
     * Deletes a review owned by the authenticated user or by an administrator and recalculates product ratings.
     *
     * @param reviewId review identifier
     * @return wrapped empty ApiResponseDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<Void> deleteReview(Long reviewId);

    /**
     * Maps a Product entity into a ProductSummaryDto for list and wishlist cards.
     *
     * @param product product entity
     * @return mapped ProductSummaryDto
     */
    ProductSummaryDto toSummaryDto(Product product);
}
