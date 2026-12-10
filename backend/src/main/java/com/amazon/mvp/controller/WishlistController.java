package com.amazon.mvp.controller;

import com.amazon.mvp.service.WishlistServices;

import com.amazon.mvp.dto.CartDto;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.validation.ValidationSequence;
import com.amazon.mvp.dto.WishlistItemDto;
import com.amazon.mvp.form.WishlistItemCreateForm;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing wishlist and save-for-later endpoints.
 */
@RestController
@RequestMapping("/api/v1/wishlist")
@RequiredArgsConstructor
@Tag(name = "Wishlist", description = "Wishlist and save-for-later item management")
public class WishlistController {

    private final WishlistServices WishlistServices;

    /**
     * Retrieves all items in the authenticated user's wishlist.
     *
     * @return wrapped list of WishlistItemDto
     */
    @GetMapping
    @Operation(summary = "Get user's wishlist")
    public ResponseEntity<ApiResponseDto<List<WishlistItemDto>>> getWishlist() {
        ApiResponseDto<List<WishlistItemDto>> response = WishlistServices.getWishlist();
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Adds a product to the authenticated user's wishlist.
     *
     * @param form validated wishlist creation payload
     * @return wrapped WishlistItemDto with HTTP 201
     */
    @PostMapping
    @Operation(summary = "Add product to wishlist")
    public ResponseEntity<ApiResponseDto<WishlistItemDto>> addToWishlist(
            @RequestBody @Validated(ValidationSequence.class) WishlistItemCreateForm form) {
        ApiResponseDto<WishlistItemDto> response = WishlistServices.addToWishlist(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Removes a product from the authenticated user's wishlist.
     *
     * @param productId product identifier
     * @return wrapped empty ApiResponseDto
     */
    @DeleteMapping("/{productId}")
    @Operation(summary = "Remove product from wishlist")
    public ResponseEntity<ApiResponseDto<Void>> removeFromWishlist(@PathVariable Long productId) {
        ApiResponseDto<Void> response = WishlistServices.removeFromWishlist(productId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Moves a product from the authenticated user's wishlist to their shopping cart.
     *
     * @param productId product identifier
     * @return wrapped updated CartDto
     */
    @PostMapping("/{productId}/move-to-cart")
    @Operation(summary = "Move wishlist item to cart")
    public ResponseEntity<ApiResponseDto<CartDto>> moveWishlistToCart(@PathVariable Long productId) {
        ApiResponseDto<CartDto> response = WishlistServices.moveToCart(productId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }
}
