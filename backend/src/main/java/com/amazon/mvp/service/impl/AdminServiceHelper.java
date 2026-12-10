package com.amazon.mvp.service.impl;

import com.amazon.mvp.dto.CategoryDto;
import com.amazon.mvp.dto.ProductDto;
import com.amazon.mvp.entity.Category;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.repository.CategoryRepository;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.service.OrderServices;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * Abstract helper providing shared constants, repository references, and DTO mapping for AdminServicesImpl.
 */
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
abstract class AdminServiceHelper {

    protected static final int LOW_STOCK_THRESHOLD = 4;
    protected static final int LOW_STOCK_DASHBOARD_LIMIT = 10;
    protected static final int MAX_PAGE_SIZE = 100;
    protected static final List<OrderStatus> REVENUE_STATUSES = List.of(
            OrderStatus.PAID,
            OrderStatus.CONFIRMED,
            OrderStatus.SHIPPED,
            OrderStatus.DELIVERED);
    protected static final List<OrderStatus> PENDING_STATUSES = List.of(
            OrderStatus.PLACED,
            OrderStatus.PAYMENT_PENDING,
            OrderStatus.PAID,
            OrderStatus.CONFIRMED);

    protected final OrderRepository orderRepository;
    protected final ProductRepository productRepository;
    protected final CategoryRepository categoryRepository;
    protected final UserRepository userRepository;
    protected final OrderServices orderServices;

    /**
     * Maps a Product entity into a full ProductDto including category details and discount percentage.
     *
     * @param product product entity
     * @return mapped ProductDto
     */
    protected ProductDto toProductDto(Product product) {
        Category category = product.getCategory();
        CategoryDto categoryDto = CategoryDto.builder()
                .id(category.getId())
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .build();

        int discountPercent = 0;
        if (product.getMrp() != null && product.getMrp().compareTo(BigDecimal.ZERO) > 0
                && product.getPrice() != null && product.getPrice().compareTo(product.getMrp()) < 0) {
            discountPercent = product.getMrp().subtract(product.getPrice())
                    .multiply(BigDecimal.valueOf(100))
                    .divide(product.getMrp(), 0, RoundingMode.HALF_UP)
                    .intValue();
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
                .discountPercent(discountPercent)
                .averageRating(product.getAverageRating())
                .reviewCount(product.getReviewCount())
                .stockQuantity(product.getStockQuantity())
                .reservedQuantity(product.getReservedQuantity())
                .availableStockQuantity(product.getAvailableStockQuantity())
                .imageUrl(product.getImageUrl())
                .galleryUrls(product.getGalleryUrls())
                .category(categoryDto)
                .isPrimeEligible(product.isPrimeEligible())
                .active(product.isActive())
                .createdAt(product.getCreatedAt())
                .build();
    }
}
