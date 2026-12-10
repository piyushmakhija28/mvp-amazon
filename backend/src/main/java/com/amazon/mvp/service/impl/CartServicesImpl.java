package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CartDto;
import com.amazon.mvp.entity.CartItem;
import com.amazon.mvp.entity.CartMergeReceipt;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.CartAddForm;
import com.amazon.mvp.form.CartMergeForm;
import com.amazon.mvp.form.CartUpdateForm;
import com.amazon.mvp.repository.CartItemRepository;
import com.amazon.mvp.repository.CartMergeReceiptRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.CartServices;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service implementation managing persistent shopping cart operations and GST total calculations.
 */
@Service
class CartServicesImpl extends CartServiceHelper implements CartServices {

    private final UserRepository userRepository;
    private final CartMergeReceiptRepository mergeReceiptRepository;

    CartServicesImpl(
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            CartMergeReceiptRepository mergeReceiptRepository) {
        super(cartItemRepository, productRepository);
        this.userRepository = userRepository;
        this.mergeReceiptRepository = mergeReceiptRepository;
    }

    @Override
    public ApiResponseDto<CartDto> getCart() {
        User user = SecurityUtils.getCurrentUser();
        return ApiResponseDto.ok(
                buildCartDto(user),
                ServiceMessageConstants.CART_FETCHED,
                HttpStatus.OK.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<CartDto> addItem(CartAddForm form) {
        User user = lockCartOwner(SecurityUtils.getCurrentUser());
        Product product = findActiveProductOrThrow(form.getProductId());
        upsertCartItem(user, product, form.getQuantity());
        return ApiResponseDto.ok(
                buildCartDto(user),
                ServiceMessageConstants.CART_ITEM_ADDED,
                HttpStatus.CREATED.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<CartDto> mergeGuestCart(CartMergeForm form) {
        User user = lockCartOwner(SecurityUtils.getCurrentUser());
        String mergeId = form.getMergeId();
        if (mergeId != null) {
            String receiptId = user.getId() + ":" + java.util.UUID.fromString(mergeId);
            if (mergeReceiptRepository.existsById(receiptId)) {
                return ApiResponseDto.ok(
                        buildCartDto(user), ServiceMessageConstants.CART_MERGED, HttpStatus.OK.value());
            }
        }
        for (var item : form.getItems()) {
            Product product = findActiveProductOrThrow(item.getProductId());
            if (product.getAvailableStockQuantity() <= 0) {
                continue;
            }
            var existing = cartItemRepository.findByUserIdAndProductId(user.getId(), product.getId()).orElse(null);
            int existingQuantity = existing == null ? 0 : existing.getQuantity();
            int mergedQuantity = Math.min(
                    existingQuantity + item.getQuantity(),
                    Math.min(MAX_ITEM_QUANTITY, product.getAvailableStockQuantity()));
            if (mergedQuantity > existingQuantity) {
                if (existing == null) {
                    cartItemRepository.save(com.amazon.mvp.entity.CartItem.builder()
                            .user(user)
                            .product(product)
                            .quantity(mergedQuantity)
                            .build());
                } else {
                    existing.setQuantity(mergedQuantity);
                    cartItemRepository.save(existing);
                }
            }
        }
        if (mergeId != null) {
            mergeReceiptRepository.save(new CartMergeReceipt(user, mergeId));
        }
        return ApiResponseDto.ok(
                buildCartDto(user),
                ServiceMessageConstants.CART_MERGED,
                HttpStatus.OK.value());
    }

    @Override
    public CartDto addProductToUserCart(User user, Product product, int quantity) {
        user = lockCartOwner(user);
        upsertCartItem(user, product, quantity);
        return buildCartDto(user);
    }

    @Override
    @Transactional
    public ApiResponseDto<CartDto> updateItem(Long itemId, CartUpdateForm form) {
        User user = lockCartOwner(SecurityUtils.getCurrentUser());
        CartItem item = cartItemRepository.findByIdAndUserId(itemId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found: " + itemId));

        Product product = item.getProduct();
        if (!product.isActive()) {
            throw new BusinessConflictException("Product is no longer available");
        }
        if (product.getAvailableStockQuantity() < form.getQuantity()) {
            throw new BusinessConflictException("Insufficient stock for product: " + product.getTitle());
        }

        item.setQuantity(form.getQuantity());
        cartItemRepository.save(item);

        return ApiResponseDto.ok(
                buildCartDto(user),
                ServiceMessageConstants.CART_ITEM_UPDATED,
                HttpStatus.OK.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<CartDto> removeItem(Long itemId) {
        User user = lockCartOwner(SecurityUtils.getCurrentUser());
        CartItem item = cartItemRepository.findByIdAndUserId(itemId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found: " + itemId));
        cartItemRepository.delete(item);
        cartItemRepository.flush();

        return ApiResponseDto.ok(
                buildCartDto(user),
                ServiceMessageConstants.CART_ITEM_REMOVED,
                HttpStatus.OK.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<Void> clearCart() {
        User user = lockCartOwner(SecurityUtils.getCurrentUser());
        cartItemRepository.deleteByUserId(user.getId());
        return ApiResponseDto.ok(
                null,
                ServiceMessageConstants.CART_CLEARED,
                HttpStatus.OK.value());
    }

    private User lockCartOwner(User authenticatedUser) {
        Long userId = authenticatedUser.getId();
        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }
}
