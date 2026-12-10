package com.amazon.mvp.controller;

import com.amazon.mvp.service.CartServices;
import com.amazon.mvp.service.WishlistServices;

import com.amazon.mvp.dto.CartDto;
import com.amazon.mvp.form.CartAddForm;
import com.amazon.mvp.form.CartUpdateForm;
import com.amazon.mvp.form.CartMergeForm;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.validation.ValidationSequence;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing persistent shopping cart operations.
 */
@RestController
@RequestMapping("/api/v1/cart")
@RequiredArgsConstructor
@Tag(name = "Cart", description = "Persistent shopping cart management")
public class CartController {

    private final CartServices CartServices;
    private final WishlistServices wishlistServices;

    /**
     * Retrieves the authenticated user's shopping cart.
     *
     * @return wrapped CartDto
     */
    @GetMapping
    @Operation(summary = "Get current user's shopping cart")
    public ResponseEntity<ApiResponseDto<CartDto>> getCart() {
        ApiResponseDto<CartDto> response = CartServices.getCart();
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Adds a product to the shopping cart or increments quantity if already present.
     *
     * @param form validated cart item add payload
     * @return wrapped CartDto with HTTP 201
     */
    @PostMapping("/items")
    @Operation(summary = "Add item to shopping cart")
    public ResponseEntity<ApiResponseDto<CartDto>> addCartItem(
            @RequestBody @Validated(ValidationSequence.class) CartAddForm form) {
        ApiResponseDto<CartDto> response = CartServices.addItem(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Merges a guest's local cart into the authenticated user's cart.
     *
     * @param form validated guest cart payload
     * @return wrapped merged CartDto
     */
    @PostMapping("/merge")
    @Operation(summary = "Merge guest cart into authenticated cart")
    public ResponseEntity<ApiResponseDto<CartDto>> mergeGuestCart(
            @RequestBody @Validated(ValidationSequence.class) CartMergeForm form) {
        ApiResponseDto<CartDto> response = CartServices.mergeGuestCart(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Moves a cart line into the user's wishlist.
     *
     * @param itemId cart item identifier
     * @return wrapped updated cart
     */
    @PostMapping("/save-for-later/{itemId}")
    @Operation(summary = "Save a cart item for later")
    public ResponseEntity<ApiResponseDto<CartDto>> saveForLater(@PathVariable Long itemId) {
        ApiResponseDto<CartDto> response = wishlistServices.saveCartItemForLater(itemId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Updates the quantity of an existing cart item.
     *
     * @param itemId cart item identifier
     * @param form   validated cart item update payload
     * @return wrapped CartDto
     */
    @PutMapping("/items/{itemId}")
    @Operation(summary = "Update cart item quantity")
    public ResponseEntity<ApiResponseDto<CartDto>> updateCartItem(
            @PathVariable Long itemId,
            @RequestBody @Validated(ValidationSequence.class) CartUpdateForm form) {
        ApiResponseDto<CartDto> response = CartServices.updateItem(itemId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Removes a specific item from the user's cart.
     *
     * @param itemId cart item identifier
     * @return wrapped CartDto
     */
    @DeleteMapping("/items/{itemId}")
    @Operation(summary = "Remove item from cart")
    public ResponseEntity<ApiResponseDto<CartDto>> removeCartItem(@PathVariable Long itemId) {
        ApiResponseDto<CartDto> response = CartServices.removeItem(itemId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Removes all items from the authenticated user's cart.
     *
     * @return wrapped empty ApiResponseDto
     */
    @DeleteMapping
    @Operation(summary = "Clear shopping cart")
    public ResponseEntity<ApiResponseDto<Void>> clearCart() {
        ApiResponseDto<Void> response = CartServices.clearCart();
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }
}
