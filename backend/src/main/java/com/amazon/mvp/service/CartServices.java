package com.amazon.mvp.service;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CartDto;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.form.CartAddForm;
import com.amazon.mvp.form.CartMergeForm;
import com.amazon.mvp.form.CartUpdateForm;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service contract managing persistent shopping cart operations and GST total calculations.
 */
public interface CartServices {

    /**
     * Retrieves the currently authenticated user's shopping cart with calculated totals.
     *
     * @return wrapped CartDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<CartDto> getCart();

    /**
     * Adds a product to the authenticated user's cart or increments its quantity.
     *
     * @param form validated cart add request
     * @return wrapped updated CartDto with HTTP 201
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<CartDto> addItem(CartAddForm form);

    /**
     * Merges guest cart items into the authenticated user's persistent cart.
     *
     * @param form validated guest cart payload
     * @return wrapped merged cart
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<CartDto> mergeGuestCart(CartMergeForm form);

    /**
     * Adds or increments a product in the specified user's cart for cross-service workflows such as wishlist move.
     *
     * @param user     target user
     * @param product  target active product
     * @param quantity quantity to add
     * @return updated CartDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRED)
    CartDto addProductToUserCart(User user, Product product, int quantity);

    /**
     * Updates the quantity of an existing cart item owned by the authenticated user.
     *
     * @param itemId cart item identifier
     * @param form   validated quantity update request
     * @return wrapped updated CartDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<CartDto> updateItem(Long itemId, CartUpdateForm form);

    /**
     * Removes a single item from the authenticated user's cart.
     *
     * @param itemId cart item identifier
     * @return wrapped updated CartDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<CartDto> removeItem(Long itemId);

    /**
     * Removes all items from the authenticated user's cart.
     *
     * @return wrapped empty ApiResponseDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<Void> clearCart();
}
