package com.amazon.mvp.service.impl;

import com.amazon.mvp.dto.CategoryDto;
import com.amazon.mvp.dto.ProductDto;
import com.amazon.mvp.dto.ProductSummaryDto;
import com.amazon.mvp.dto.ReviewDto;
import com.amazon.mvp.entity.Category;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.Review;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.repository.CategoryRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.ReviewRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Expression;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Locale;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

/**
 * Abstract helper providing catalog specification building, rating recalculation, and DTO mapping for ProductServicesImpl.
 */
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
abstract class ProductServiceHelper {

    protected static final int MAX_PAGE_SIZE = 100;

    protected final ProductRepository productRepository;
    protected final CategoryRepository categoryRepository;
    protected final ReviewRepository reviewRepository;

    /**
     * Loads an active catalog product or throws ResourceNotFoundException.
     *
     * @param productId product identifier
     * @return active Product entity
     */
    protected Product findActiveProductOrThrow(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        if (!product.isActive()) {
            throw new ResourceNotFoundException("Product not found: " + productId);
        }
        return product;
    }

    /**
     * Recalculates and persists a product's average rating and review count from its reviews.
     *
     * @param product target product entity
     */
    protected void recalculateProductRating(Product product) {
        List<Object[]> rows = reviewRepository.findRatingStatistics(product.getId());
        Object[] statistics = rows.isEmpty() ? new Object[] {0.0, 0L} : rows.get(0);
        double avg = statistics[0] instanceof Number value ? value.doubleValue() : 0.0;
        int count = statistics[1] instanceof Number value ? value.intValue() : 0;
        double roundedAvg = Math.round(avg * 10.0) / 10.0;
        product.setReviewCount(count);
        product.setAverageRating(roundedAvg);
        productRepository.save(product);
    }

    /**
     * Builds a dynamic JPA Specification for catalog search and filtering.
     *
     * @param query        optional keyword query
     * @param categoryId   optional category ID
     * @param categorySlug optional category slug
     * @param minPrice     optional minimum price
     * @param maxPrice     optional maximum price
     * @param minRating    optional minimum average rating
     * @param brand        optional case-insensitive exact brand
     * @param minDiscountPercent optional minimum rounded discount percentage
     * @param inStockOnly  whether to restrict to in-stock products
     * @return JPA Specification for Product
     */
    protected Specification<Product> buildProductSpecification(
            String query,
            Long categoryId,
            String categorySlug,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Double minRating,
            String brand,
            Integer minDiscountPercent,
            boolean inStockOnly) {
        return (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));

            if (query != null && !query.isBlank()) {
                String pattern = "%" + escapeLike(query.trim().toLowerCase(Locale.ROOT)) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern, '!'),
                        cb.like(cb.lower(cb.coalesce(root.get("brand"), "")), pattern, '!'),
                        cb.like(cb.lower(root.get("description")), pattern, '!')));
            }

            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            } else if (categorySlug != null && !categorySlug.isBlank()) {
                predicates.add(cb.equal(
                        cb.lower(root.get("category").get("slug")),
                        categorySlug.trim().toLowerCase(Locale.ROOT)));
            }

            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("price"), minPrice));
            }
            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("price"), maxPrice));
            }
            if (minRating != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("averageRating"), minRating));
            }
            if (minDiscountPercent != null && minDiscountPercent > 0) {
                Expression<BigDecimal> mrp = root.get("mrp");
                Expression<BigDecimal> price = root.get("price");
                BigDecimal percentBoundary = BigDecimal.valueOf(minDiscountPercent)
                        .subtract(new BigDecimal("0.5"));
                Expression<BigDecimal> discountNumerator = cb.prod(
                        cb.diff(mrp, price), cb.literal(BigDecimal.valueOf(100)));
                Expression<BigDecimal> minimumNumerator = cb.prod(mrp, cb.literal(percentBoundary));
                predicates.add(cb.and(
                        cb.greaterThan(mrp, price),
                        cb.greaterThanOrEqualTo(discountNumerator, minimumNumerator)));
            }
            if (brand != null && !brand.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("brand")), brand.trim().toLowerCase(Locale.ROOT)));
            }
            if (inStockOnly) {
                predicates.add(cb.greaterThan(
                        cb.diff(root.get("stockQuantity"), root.get("reservedQuantity")), 0));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    /**
     * Resolves a Spring Data Sort strategy from a client sort key.
     *
     * @param sortBy sort key
     * @return resolved Sort
     */
    protected Sort resolveSort(String sortBy) {
        if (sortBy == null) {
            return Sort.by(Sort.Order.desc("averageRating"), Sort.Order.desc("reviewCount"), Sort.Order.desc("id"));
        }
        return switch (sortBy) {
            case "price_asc" -> Sort.by(Sort.Order.asc("price"), Sort.Order.asc("id"));
            case "price_desc" -> Sort.by(Sort.Order.desc("price"), Sort.Order.desc("id"));
            case "rating_desc", "relevance" -> Sort.by(
                    Sort.Order.desc("averageRating"), Sort.Order.desc("reviewCount"), Sort.Order.desc("id"));
            case "newest" -> Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
            default -> throw new com.amazon.mvp.exception.BadRequestException("Unsupported sortBy value: " + sortBy);
        };
    }

    private String escapeLike(String value) {
        return value.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    /**
     * Maps a Product entity into a full ProductDto.
     *
     * @param product product entity
     * @return mapped ProductDto
     */
    protected ProductDto toProductDto(Product product) {
        Map<Integer, Long> ratingHistogram = new LinkedHashMap<>();
        for (int rating = 5; rating >= 1; rating--) {
            ratingHistogram.put(rating, 0L);
        }
        List<Object[]> distribution = reviewRepository.findRatingHistogram(product.getId());
        if (distribution != null) {
            for (Object[] row : distribution) {
                ratingHistogram.put(((Number) row[0]).intValue(), ((Number) row[1]).longValue());
            }
        }
        return ProductDto.builder()
                .id(product.getId())
                .sku(product.getSku())
                .title(product.getTitle())
                .brand(product.getBrand())
                .description(product.getDescription())
                .price(product.getPrice())
                .mrp(product.getMrp())
                .gstRatePercent(product.getGstRatePercent())
                .hsnCode(product.getHsnCode())
                .discountPercent(calculateDiscountPercent(product.getPrice(), product.getMrp()))
                .averageRating(product.getAverageRating())
                .reviewCount(product.getReviewCount())
                .ratingHistogram(ratingHistogram)
                .stockQuantity(product.getStockQuantity())
                .reservedQuantity(product.getReservedQuantity())
                .availableStockQuantity(product.getAvailableStockQuantity())
                .imageUrl(product.getImageUrl())
                .galleryUrls(product.getGalleryUrls())
                .category(product.getCategory() != null ? toCategoryDto(product.getCategory()) : null)
                .isPrimeEligible(product.isPrimeEligible())
                .active(product.isActive())
                .createdAt(product.getCreatedAt())
                .build();
    }

    /**
     * Maps a Category entity into a CategoryDto with active product count.
     *
     * @param category category entity
     * @return mapped CategoryDto
     */
    protected CategoryDto toCategoryDto(Category category) {
        return toCategoryDto(category, productRepository.countByCategoryIdAndActiveTrue(category.getId()));
    }

    /**
     * Maps a Category entity into a CategoryDto using a precomputed active product count.
     *
     * @param category category entity
     * @param productCount active products in the category
     * @return mapped CategoryDto
     */
    protected CategoryDto toCategoryDto(Category category, long productCount) {
        return CategoryDto.builder()
                .id(category.getId())
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .active(category.isActive())
                .displayOrder(category.getDisplayOrder())
                .productCount(productCount)
                .build();
    }

    /**
     * Maps a Review entity into a ReviewDto.
     *
     * @param review review entity
     * @return mapped ReviewDto
     */
    protected ReviewDto toReviewDto(Review review) {
        return ReviewDto.builder()
                .id(review.getId())
                .productId(review.getProduct().getId())
                .userId(review.getUser().getId())
                .authorName(review.getUser().getFullName())
                .rating(review.getRating())
                .title(review.getTitle())
                .comment(review.getComment())
                .verifiedPurchase(review.isVerifiedPurchase())
                .createdAt(review.getCreatedAt())
                .build();
    }

    /**
     * Calculates the integer discount percentage between selling price and MRP.
     *
     * @param price selling price
     * @param mrp   maximum retail price
     * @return rounded discount percentage
     */
    protected int calculateDiscountPercent(BigDecimal price, BigDecimal mrp) {
        if (price == null || mrp == null || mrp.compareTo(BigDecimal.ZERO) <= 0 || mrp.compareTo(price) <= 0) {
            return 0;
        }
        return mrp.subtract(price)
                .multiply(BigDecimal.valueOf(100))
                .divide(mrp, 0, RoundingMode.HALF_UP)
                .intValue();
    }
}
