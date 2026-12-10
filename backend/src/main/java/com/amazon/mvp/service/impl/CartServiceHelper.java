package com.amazon.mvp.service.impl;

import com.amazon.mvp.dto.CartDto;
import com.amazon.mvp.dto.CartItemDto;
import com.amazon.mvp.entity.CartItem;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.repository.CartItemRepository;
import com.amazon.mvp.repository.ProductRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * Abstract helper providing shared cart calculations, stock validation, and DTO mapping for CartServicesImpl.
 */
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
abstract class CartServiceHelper {

    protected static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("499.00");
    protected static final BigDecimal STANDARD_SHIPPING_FEE = new BigDecimal("49.00");
    protected static final int MAX_ITEM_QUANTITY = 20;

    protected final CartItemRepository cartItemRepository;
    protected final ProductRepository productRepository;

    /**
     * Inserts or increments a product in the target user's cart after validating stock and quantity limits.
     *
     * @param user          target user
     * @param product       target product
     * @param quantityToAdd quantity to add
     */
    protected void upsertCartItem(User user, Product product, int quantityToAdd) {
        CartItem existing = cartItemRepository.findByUserIdAndProductId(user.getId(), product.getId())
                .orElse(null);

        int newQuantity = existing == null ? quantityToAdd : existing.getQuantity() + quantityToAdd;
        if (newQuantity > MAX_ITEM_QUANTITY) {
            throw new BusinessConflictException("Maximum allowed quantity per item is " + MAX_ITEM_QUANTITY);
        }
        if (product.getAvailableStockQuantity() < newQuantity) {
            throw new BusinessConflictException("Insufficient stock for product: " + product.getTitle());
        }

        if (existing == null) {
            cartItemRepository.save(CartItem.builder()
                    .user(user)
                    .product(product)
                    .quantity(newQuantity)
                    .build());
        } else {
            existing.setQuantity(newQuantity);
            cartItemRepository.save(existing);
        }
    }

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
     * Builds the full CartDto with GST and grand total calculations for the given user.
     *
     * @param user cart owner
     * @return populated CartDto
     */
    protected CartDto buildCartDto(User user) {
        List<CartItem> entities = cartItemRepository.findByUserIdOrderByCreatedAtAsc(user.getId());
        List<CartItemDto> items = entities.stream().map(this::toCartItemDto).toList();

        int totalItems = items.stream().mapToInt(CartItemDto::getQuantity).sum();
        BigDecimal subtotal = items.stream()
                .map(CartItemDto::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal estimatedGst = entities.stream()
                .map(item -> item.getProduct().getPrice()
                        .multiply(BigDecimal.valueOf(item.getQuantity()))
                        .multiply(item.getProduct().getGstRatePercent().movePointLeft(2))
                        .setScale(2, RoundingMode.HALF_UP))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal deliveryFee = subtotal.signum() == 0 || subtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : STANDARD_SHIPPING_FEE;
        BigDecimal grandTotal = subtotal.add(estimatedGst).add(deliveryFee).setScale(2, RoundingMode.HALF_UP);

        return CartDto.builder()
                .id(user.getId())
                .items(items)
                .totalItems(totalItems)
                .subtotal(subtotal)
                .estimatedGst(estimatedGst)
                .deliveryFee(deliveryFee)
                .grandTotal(grandTotal)
                .build();
    }

    /**
     * Maps a CartItem entity to an outbound CartItemDto.
     *
     * @param item cart item entity
     * @return mapped CartItemDto
     */
    protected CartItemDto toCartItemDto(CartItem item) {
        Product product = item.getProduct();
        BigDecimal unitPrice = product.getPrice().setScale(2, RoundingMode.HALF_UP);
        BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()))
                .setScale(2, RoundingMode.HALF_UP);
        return CartItemDto.builder()
                .id(item.getId())
                .productId(product.getId())
                .title(product.getTitle())
                .imageUrl(product.getImageUrl())
                .unitPrice(unitPrice)
                .quantity(item.getQuantity())
                .lineTotal(lineTotal)
                .availableStockQuantity(product.getAvailableStockQuantity())
                .inStock(product.isActive() && product.getAvailableStockQuantity() >= item.getQuantity())
                .build();
    }
}
