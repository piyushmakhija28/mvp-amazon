package com.amazon.mvp.service;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CartDto;
import com.amazon.mvp.dto.WishlistItemDto;
import com.amazon.mvp.form.WishlistItemCreateForm;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service contract managing customer wishlist items and move-to-cart transitions.
 */
public interface WishlistServices {

    /**
     * Retrieves all products saved in the authenticated user's wishlist.
     *
     * @return wrapped list of WishlistItemDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<List<WishlistItemDto>> getWishlist();

    /**
     * Adds a product to the authenticated user's wishlist.
     *
     * @param form validated wishlist creation payload
     * @return wrapped WishlistItemDto with HTTP 201
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<WishlistItemDto> addToWishlist(WishlistItemCreateForm form);

    /**
     * Removes a product from the authenticated user's wishlist.
     *
     * @param productId product identifier
     * @return wrapped empty ApiResponseDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<Void> removeFromWishlist(Long productId);

    /**
     * Moves a product from the authenticated user's wishlist into their shopping cart.
     *
     * @param productId product identifier
     * @return wrapped updated CartDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<CartDto> moveToCart(Long productId);

    /**
     * Moves an authenticated user's cart line into the wishlist.
     *
     * @param cartItemId cart item identifier
     * @return wrapped updated cart
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<CartDto> saveCartItemForLater(Long cartItemId);
}
