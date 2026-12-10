package com.amazon.mvp.service.impl;

import com.amazon.mvp.dto.WishlistItemDto;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.WishlistItem;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.CartItemRepository;
import com.amazon.mvp.repository.WishlistItemRepository;
import com.amazon.mvp.service.CartServices;
import com.amazon.mvp.service.ProductServices;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * Abstract helper providing shared wishlist lookups and DTO mapping for WishlistServicesImpl.
 */
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
abstract class WishlistServiceHelper {

    protected final WishlistItemRepository wishlistItemRepository;
    protected final ProductRepository productRepository;
    protected final ProductServices productServices;
    protected final CartServices cartServices;
    protected final CartItemRepository cartItemRepository;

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
     * Maps a WishlistItem entity into an outbound WishlistItemDto.
     *
     * @param item wishlist item entity
     * @return mapped WishlistItemDto
     */
    protected WishlistItemDto toDto(WishlistItem item) {
        return WishlistItemDto.builder()
                .id(item.getId())
                .product(productServices.toSummaryDto(item.getProduct()))
                .addedAt(item.getCreatedAt())
                .build();
    }
}
