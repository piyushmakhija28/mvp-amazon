package com.amazon.mvp.controller;

import com.amazon.mvp.service.ProductServices;

import com.amazon.mvp.dto.CategoryDto;
import com.amazon.mvp.dto.ProductDto;
import com.amazon.mvp.dto.ProductSummaryDto;
import com.amazon.mvp.dto.ReviewDto;
import com.amazon.mvp.form.ReviewCreateForm;
import com.amazon.mvp.form.ReviewUpdateForm;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.validation.ValidationSequence;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing public catalog browsing, category listing, and product review endpoints.
 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Products", description = "Public catalog browsing, search, filtering, sorting, categories, and reviews")
public class ProductController {

    private final ProductServices ProductServices;

    /**
     * Searches, filters, and sorts active catalog products.
     *
     * @param q            optional search keyword
     * @param categoryId   optional category ID filter
     * @param categorySlug optional category slug filter
     * @param minPrice     optional minimum price filter
     * @param maxPrice     optional maximum price filter
     * @param minRating    optional minimum average rating filter
     * @param brand        optional case-insensitive exact brand filter
     * @param minDiscountPercent optional minimum rounded discount percentage (0 through 100)
     * @param inStockOnly  optional in-stock filter flag
     * @param sortBy       sort order key
     * @param page         zero-based page index
     * @param size         page size
     * @return wrapped paginated ProductSummaryDto list
     */
    @GetMapping("/products")
    @Operation(summary = "Search, filter, and sort products")
    public ResponseEntity<ApiResponseDto<PageResponseDto<ProductSummaryDto>>> listProducts(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String categorySlug,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Double minRating,
            @RequestParam(required = false) String brand,
            @RequestParam(required = false) Integer minDiscountPercent,
            @RequestParam(defaultValue = "false") boolean inStockOnly,
            @RequestParam(defaultValue = "relevance") String sortBy,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        ApiResponseDto<PageResponseDto<ProductSummaryDto>> response = ProductServices.listProducts(
                q, categoryId, categorySlug, minPrice, maxPrice, minRating, brand, minDiscountPercent,
                inStockOnly, sortBy, page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Returns a short list of matching products for search autocomplete.
     *
     * @param q search text
     * @return wrapped matching product summaries
     */
    @GetMapping("/products/suggest")
    @Operation(summary = "Suggest products for search autocomplete")
    public ResponseEntity<ApiResponseDto<List<ProductSummaryDto>>> suggestProducts(
            @RequestParam String q) {
        ApiResponseDto<List<ProductSummaryDto>> response = ProductServices.suggestProducts(q);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Lists all product categories with active product counts.
     *
     * @return wrapped list of CategoryDto
     */
    @GetMapping("/products/categories")
    @Operation(summary = "List all product categories")
    public ResponseEntity<ApiResponseDto<List<CategoryDto>>> listCategories() {
        ApiResponseDto<List<CategoryDto>> response = ProductServices.listCategories();
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Retrieves full details for a single product by ID.
     *
     * @param productId unique product identifier
     * @return wrapped ProductDto
     */
    @GetMapping("/products/{productId}")
    @Operation(summary = "Get product details by ID")
    public ResponseEntity<ApiResponseDto<ProductDto>> getProductById(@PathVariable Long productId) {
        ApiResponseDto<ProductDto> response = ProductServices.getProductById(productId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    @GetMapping("/products/{productId}/related")
    @Operation(summary = "List related products")
    public ResponseEntity<ApiResponseDto<List<ProductSummaryDto>>> relatedProducts(
            @PathVariable Long productId, @RequestParam(defaultValue = "4") int limit) {
        ApiResponseDto<List<ProductSummaryDto>> response = ProductServices.relatedProducts(productId, limit);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Lists paginated customer reviews for a product.
     *
     * @param productId product identifier
     * @param page      zero-based page index
     * @param size      page size
     * @return wrapped paginated ReviewDto list
     */
    @GetMapping("/products/{productId}/reviews")
    @Operation(summary = "List reviews for a product")
    public ResponseEntity<ApiResponseDto<PageResponseDto<ReviewDto>>> listProductReviews(
            @PathVariable Long productId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        ApiResponseDto<PageResponseDto<ReviewDto>> response =
                ProductServices.listProductReviews(productId, page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Submits a new customer review for a product.
     *
     * @param productId product identifier
     * @param form      validated review creation payload
     * @return wrapped created ReviewDto with HTTP 201
     */
    @PostMapping("/products/{productId}/reviews")
    @Operation(summary = "Create a product review")
    public ResponseEntity<ApiResponseDto<ReviewDto>> createReview(
            @PathVariable Long productId,
            @RequestBody @Validated(ValidationSequence.class) ReviewCreateForm form) {
        ApiResponseDto<ReviewDto> response = ProductServices.createReview(productId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Updates an existing review owned by the authenticated user.
     *
     * @param reviewId review identifier
     * @param form     validated review update payload
     * @return wrapped updated ReviewDto
     */
    @PutMapping("/reviews/{reviewId}")
    @Operation(summary = "Update an existing review")
    public ResponseEntity<ApiResponseDto<ReviewDto>> updateReview(
            @PathVariable Long reviewId,
            @RequestBody @Validated(ValidationSequence.class) ReviewUpdateForm form) {
        ApiResponseDto<ReviewDto> response = ProductServices.updateReview(reviewId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Deletes a review owned by the authenticated user or an administrator.
     *
     * @param reviewId review identifier
     * @return wrapped empty ApiResponseDto
     */
    @DeleteMapping("/reviews/{reviewId}")
    @Operation(summary = "Delete a review")
    public ResponseEntity<ApiResponseDto<Void>> deleteReview(@PathVariable Long reviewId) {
        ApiResponseDto<Void> response = ProductServices.deleteReview(reviewId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }
}
