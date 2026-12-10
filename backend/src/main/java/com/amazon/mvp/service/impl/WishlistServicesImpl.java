package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CartDto;
import com.amazon.mvp.dto.WishlistItemDto;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.entity.WishlistItem;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.WishlistItemCreateForm;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.CartItemRepository;
import com.amazon.mvp.repository.WishlistItemRepository;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.CartServices;
import com.amazon.mvp.service.ProductServices;
import com.amazon.mvp.service.WishlistServices;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service implementation managing customer wishlist items and move-to-cart transitions.
 */
@Service
class WishlistServicesImpl extends WishlistServiceHelper implements WishlistServices {

    WishlistServicesImpl(
            WishlistItemRepository wishlistItemRepository,
            ProductRepository productRepository,
            ProductServices productServices,
            CartServices cartServices,
            CartItemRepository cartItemRepository) {
        super(wishlistItemRepository, productRepository, productServices, cartServices, cartItemRepository);
    }

    @Override
    public ApiResponseDto<List<WishlistItemDto>> getWishlist() {
        User user = SecurityUtils.getCurrentUser();
        List<WishlistItemDto> items = wishlistItemRepository
                .findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(this::toDto)
                .toList();
        return ApiResponseDto.ok(
                items,
                ServiceMessageConstants.WISHLIST_FETCHED,
                HttpStatus.OK.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<WishlistItemDto> addToWishlist(WishlistItemCreateForm form) {
        User user = SecurityUtils.getCurrentUser();
        Product product = findActiveProductOrThrow(form.getProductId());

        if (wishlistItemRepository.existsByUserIdAndProductId(user.getId(), product.getId())) {
            throw new BusinessConflictException("Product is already in your wishlist");
        }

        WishlistItem saved = wishlistItemRepository.save(WishlistItem.builder()
                .user(user)
                .product(product)
                .build());

        return ApiResponseDto.ok(
                toDto(saved),
                ServiceMessageConstants.WISHLIST_ADDED,
                HttpStatus.CREATED.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<Void> removeFromWishlist(Long productId) {
        User user = SecurityUtils.getCurrentUser();
        WishlistItem item = wishlistItemRepository.findByUserIdAndProductId(user.getId(), productId)
                .orElseThrow(() -> new ResourceNotFoundException("Wishlist item not found for product: " + productId));
        wishlistItemRepository.delete(item);

        return ApiResponseDto.ok(
                null,
                ServiceMessageConstants.WISHLIST_REMOVED,
                HttpStatus.OK.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<CartDto> moveToCart(Long productId) {
        User user = SecurityUtils.getCurrentUser();
        WishlistItem item = wishlistItemRepository.findByUserIdAndProductId(user.getId(), productId)
                .orElseThrow(() -> new ResourceNotFoundException("Wishlist item not found for product: " + productId));

        Product product = item.getProduct();
        if (!product.isActive()) {
            throw new BusinessConflictException("Product is no longer available");
        }

        CartDto updatedCart = cartServices.addProductToUserCart(user, product, 1);
        wishlistItemRepository.delete(item);

        return ApiResponseDto.ok(
                updatedCart,
                ServiceMessageConstants.WISHLIST_MOVED_TO_CART,
                HttpStatus.OK.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<CartDto> saveCartItemForLater(Long cartItemId) {
        User user = SecurityUtils.getCurrentUser();
        var cartItem = cartItemRepository.findByIdAndUserId(cartItemId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found: " + cartItemId));
        Product product = cartItem.getProduct();
        if (!product.isActive()) {
            throw new BusinessConflictException("Product is no longer available");
        }
        if (!wishlistItemRepository.existsByUserIdAndProductId(user.getId(), product.getId())) {
            wishlistItemRepository.save(WishlistItem.builder().user(user).product(product).build());
        }
        cartItemRepository.delete(cartItem);
        cartItemRepository.flush();
        CartDto updatedCart = cartServices.getCart().getData();
        return ApiResponseDto.ok(updatedCart, ServiceMessageConstants.CART_ITEM_SAVED_FOR_LATER, HttpStatus.OK.value());
    }
}
