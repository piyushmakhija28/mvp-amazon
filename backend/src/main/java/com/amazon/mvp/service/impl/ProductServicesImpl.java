package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CategoryDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.ProductDto;
import com.amazon.mvp.dto.ProductSummaryDto;
import com.amazon.mvp.dto.ReviewDto;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.Review;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ForbiddenException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.ReviewCreateForm;
import com.amazon.mvp.form.ReviewUpdateForm;
import com.amazon.mvp.repository.CategoryRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.ReviewRepository;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.ProductServices;
import java.math.BigDecimal;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service implementation handling public product catalog browsing, search, category listing, and customer reviews.
 */
@Service
class ProductServicesImpl extends ProductServiceHelper implements ProductServices {

    private final OrderRepository orderRepository;

    ProductServicesImpl(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            ReviewRepository reviewRepository,
            OrderRepository orderRepository) {
        super(productRepository, categoryRepository, reviewRepository);
        this.orderRepository = orderRepository;
    }

    @Override
    public ApiResponseDto<PageResponseDto<ProductSummaryDto>> listProducts(
            String query,
            Long categoryId,
            String categorySlug,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Double minRating,
            boolean inStockOnly,
            String sortBy,
            int page,
            int size) {
        return listProducts(query, categoryId, categorySlug, minPrice, maxPrice, minRating, null, null,
                inStockOnly, sortBy, page, size);
    }

    @Override
    public ApiResponseDto<PageResponseDto<ProductSummaryDto>> listProducts(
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
            int size) {
        return listProducts(query, categoryId, categorySlug, minPrice, maxPrice, minRating, brand, null,
                inStockOnly, sortBy, page, size);
    }

    @Override
    public ApiResponseDto<PageResponseDto<ProductSummaryDto>> listProducts(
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
            int size) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new BadRequestException("minPrice must not exceed maxPrice");
        }
        if (categoryId != null && categoryId <= 0) {
            throw new BadRequestException("categoryId must be positive");
        }
        if ((minPrice != null && minPrice.signum() < 0) || (maxPrice != null && maxPrice.signum() < 0)) {
            throw new BadRequestException("Price filters must be nonnegative");
        }
        if (minRating != null && (minRating < 0 || minRating > 5)) {
            throw new BadRequestException("minRating must be between 0 and 5");
        }
        if (minDiscountPercent != null && (minDiscountPercent < 0 || minDiscountPercent > 100)) {
            throw new BadRequestException("minDiscountPercent must be between 0 and 100");
        }
        if ((query != null && query.length() > 200) || (brand != null && brand.length() > 100)) {
            throw new BadRequestException("Search query or brand filter exceeds the supported length");
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize, resolveSort(sortBy));

        Specification<Product> spec = buildProductSpecification(
                query, categoryId, categorySlug, minPrice, maxPrice, minRating, brand, minDiscountPercent, inStockOnly);

        Page<ProductSummaryDto> mapped = productRepository.findAll(spec, pageable).map(this::toSummaryDto);
        return ApiResponseDto.ok(
                PageResponseDto.from(mapped),
                ServiceMessageConstants.PRODUCTS_FETCHED,
                HttpStatus.OK.value());
    }

    @Override
    public ApiResponseDto<List<ProductSummaryDto>> suggestProducts(String query) {
        if (query != null && query.length() > 200) {
            throw new BadRequestException("Search query exceeds the supported length");
        }
        if (query == null || query.isBlank()) {
            return ApiResponseDto.ok(List.of(), ServiceMessageConstants.PRODUCTS_FETCHED, HttpStatus.OK.value());
        }
        List<ProductSummaryDto> suggestions = productRepository
                .suggestByText(query.trim().toLowerCase(Locale.ROOT).replace("!", "!!")
                        .replace("%", "!%").replace("_", "!_"), org.springframework.data.domain.PageRequest.of(0, 5))
                .stream()
                .map(this::toSummaryDto)
                .toList();
        return ApiResponseDto.ok(suggestions, ServiceMessageConstants.PRODUCTS_FETCHED, HttpStatus.OK.value());
    }

    @Override
    public ApiResponseDto<List<ProductSummaryDto>> relatedProducts(Long productId, int limit) {
        Product product = findActiveProductOrThrow(productId);
        int safeLimit = Math.min(12, Math.max(1, limit));
        List<ProductSummaryDto> related = productRepository
                .findRelated(product.getCategory().getId(), productId, PageRequest.of(0, safeLimit))
                .stream().map(this::toSummaryDto).toList();
        return ApiResponseDto.ok(related, ServiceMessageConstants.PRODUCTS_FETCHED, HttpStatus.OK.value());
    }

    @Override
    public ApiResponseDto<ProductDto> getProductById(Long productId) {
        Product product = findActiveProductOrThrow(productId);
        return ApiResponseDto.ok(
                toProductDto(product),
                ServiceMessageConstants.PRODUCT_FETCHED,
                HttpStatus.OK.value());
    }

    @Override
    public ApiResponseDto<List<CategoryDto>> listCategories() {
        Map<Long, Long> activeProductCounts = new HashMap<>();
        productRepository.countActiveProductsByCategory().forEach(row ->
                activeProductCounts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue()));
        List<CategoryDto> categories = categoryRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc().stream()
                .map(category -> toCategoryDto(category, activeProductCounts.getOrDefault(category.getId(), 0L)))
                .toList();
        return ApiResponseDto.ok(
                categories,
                ServiceMessageConstants.CATEGORIES_FETCHED,
                HttpStatus.OK.value());
    }

    @Override
    public ApiResponseDto<PageResponseDto<ReviewDto>> listProductReviews(Long productId, int page, int size) {
        findActiveProductOrThrow(productId);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        Page<ReviewDto> reviews = reviewRepository
                .findByProductIdAndHiddenFalseOrderByCreatedAtDescIdDesc(productId, pageable)
                .map(this::toReviewDto);
        return ApiResponseDto.ok(
                PageResponseDto.from(reviews),
                ServiceMessageConstants.REVIEWS_FETCHED,
                HttpStatus.OK.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<ReviewDto> createReview(Long productId, ReviewCreateForm form) {
        User user = SecurityUtils.getCurrentUser();
        Product product = lockActiveProductForReview(productId);

        if (reviewRepository.existsByProductIdAndUserId(productId, user.getId())) {
            throw new BusinessConflictException("You have already reviewed this product");
        }

        boolean verifiedPurchase = orderRepository.existsPurchaseForReview(
                user.getId(), productId,
                Set.of(OrderStatus.PAID, OrderStatus.CONFIRMED, OrderStatus.SHIPPED, OrderStatus.DELIVERED));

        Review review = Review.builder()
                .product(product)
                .user(user)
                .rating(form.getRating())
                .title(form.getTitle().trim())
                .comment(form.getComment().trim())
                .verifiedPurchase(verifiedPurchase)
                .build();

        Review saved = reviewRepository.save(review);
        recalculateProductRating(product);

        return ApiResponseDto.ok(
                toReviewDto(saved),
                ServiceMessageConstants.REVIEW_CREATED,
                HttpStatus.CREATED.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<ReviewDto> updateReview(Long reviewId, ReviewUpdateForm form) {
        User user = SecurityUtils.getCurrentUser();
        Long productId = reviewRepository.findProductIdById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found: " + reviewId));
        Product product = lockActiveProductForReview(productId);
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found: " + reviewId));

        if (!review.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("You can only modify your own reviews");
        }

        if (form.getRating() != null) {
            review.setRating(form.getRating());
        }
        if (form.getTitle() != null && !form.getTitle().isBlank()) {
            review.setTitle(form.getTitle().trim());
        }
        if (form.getComment() != null && !form.getComment().isBlank()) {
            review.setComment(form.getComment().trim());
        }

        Review saved = reviewRepository.save(review);
        recalculateProductRating(product);

        return ApiResponseDto.ok(
                toReviewDto(saved),
                ServiceMessageConstants.REVIEW_UPDATED,
                HttpStatus.OK.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<Void> deleteReview(Long reviewId) {
        User user = SecurityUtils.getCurrentUser();
        Long productId = reviewRepository.findProductIdById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found: " + reviewId));
        Product product = lockActiveProductForReview(productId);
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found: " + reviewId));

        boolean isOwner = review.getUser().getId().equals(user.getId());
        boolean isAdmin = user.getRole() == Role.ADMIN;
        if (!isOwner && !isAdmin) {
            throw new ForbiddenException("You are not authorized to delete this review");
        }

        reviewRepository.delete(review);
        reviewRepository.flush();
        recalculateProductRating(product);

        return ApiResponseDto.ok(
                null,
                ServiceMessageConstants.REVIEW_DELETED,
                HttpStatus.OK.value());
    }

    private Product lockActiveProductForReview(Long productId) {
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        if (!product.isActive()) {
            throw new ResourceNotFoundException("Product not found: " + productId);
        }
        return product;
    }

    @Override
    public ProductSummaryDto toSummaryDto(Product product) {
        return ProductSummaryDto.builder()
                .id(product.getId())
                .sku(product.getSku())
                .title(product.getTitle())
                .brand(product.getBrand())
                .price(product.getPrice())
                .mrp(product.getMrp())
                .discountPercent(calculateDiscountPercent(product.getPrice(), product.getMrp()))
                .averageRating(product.getAverageRating())
                .reviewCount(product.getReviewCount())
                .stockQuantity(product.getStockQuantity())
                .availableStockQuantity(product.getAvailableStockQuantity())
                .imageUrl(product.getImageUrl())
                .categoryName(product.getCategory() != null ? product.getCategory().getName() : null)
                .isPrimeEligible(product.isPrimeEligible())
                .build();
    }
}
