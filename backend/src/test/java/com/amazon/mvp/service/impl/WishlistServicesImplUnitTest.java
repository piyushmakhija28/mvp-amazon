package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CartDto;
import com.amazon.mvp.dto.ProductSummaryDto;
import com.amazon.mvp.dto.WishlistItemDto;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.entity.WishlistItem;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.WishlistItemCreateForm;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.CartItemRepository;
import com.amazon.mvp.repository.WishlistItemRepository;
import com.amazon.mvp.security.CustomUserDetails;
import com.amazon.mvp.service.CartServices;
import com.amazon.mvp.service.ProductServices;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Triad unit tests for {@link WishlistServicesImpl} covering wishlist retrieval, addition, removal, and move-to-cart.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WishlistServicesImpl Unit Tests")
class WishlistServicesImplUnitTest {

    @Mock
    private WishlistItemRepository wishlistItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductServices productServices;

    @Mock
    private CartServices cartServices;

    private WishlistServicesImpl wishlistService;
    private User customer;
    private Product product;

    /**
     * Initializes the wishlist service and authenticated customer context before each test.
     */
    @BeforeEach
    void setUp() {
        wishlistService = new WishlistServicesImpl(
                wishlistItemRepository,
                productRepository,
                productServices,
                cartServices,
                cartItemRepository);

        customer = User.builder().id(1L).fullName("Ananya").email("ananya@example.com").role(Role.CUSTOMER).enabled(true).build();
        product = Product.builder().id(20L).title("Kindle Paperwhite").price(new BigDecimal("13999.00")).active(true).build();

        CustomUserDetails details = new CustomUserDetails(customer);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));
    }

    /**
     * Clears the Spring Security context after each test.
     */
    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Verifies getWishlist maps persisted wishlist items using ProductServices.
     */
    @Test
    @DisplayName("should return user wishlist items mapped to DTOs")
    void shouldReturnWishlistItems() {
        WishlistItem item = WishlistItem.builder().id(1L).user(customer).product(product).build();
        ProductSummaryDto summary = ProductSummaryDto.builder().id(20L).title("Kindle Paperwhite").build();

        given(wishlistItemRepository.findByUserIdOrderByCreatedAtDesc(1L)).willReturn(List.of(item));
        given(productServices.toSummaryDto(product)).willReturn(summary);

        ApiResponseDto<List<WishlistItemDto>> response = wishlistService.getWishlist();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData()).hasSize(1);
        assertThat(response.getData().get(0).getProduct().getTitle()).isEqualTo("Kindle Paperwhite");
    }

    /**
     * Verifies addToWishlist persists a new item and returns HTTP 201.
     */
    @Test
    @DisplayName("should add active product to wishlist and return 201")
    void shouldAddToWishlist() {
        WishlistItemCreateForm form = new WishlistItemCreateForm();
        form.setProductId(20L);

        WishlistItem saved = WishlistItem.builder().id(5L).user(customer).product(product).build();
        ProductSummaryDto summary = ProductSummaryDto.builder().id(20L).title("Kindle Paperwhite").build();

        given(productRepository.findById(20L)).willReturn(Optional.of(product));
        given(wishlistItemRepository.existsByUserIdAndProductId(1L, 20L)).willReturn(false);
        given(wishlistItemRepository.save(any(WishlistItem.class))).willReturn(saved);
        given(productServices.toSummaryDto(product)).willReturn(summary);

        ApiResponseDto<WishlistItemDto> response = wishlistService.addToWishlist(form);

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getData().getId()).isEqualTo(5L);
    }

    /**
     * Verifies duplicate wishlist addition throws BusinessConflictException.
     */
    @Test
    @DisplayName("should throw BusinessConflictException when product already in wishlist")
    void shouldThrowConflictOnDuplicateWishlistItem() {
        WishlistItemCreateForm form = new WishlistItemCreateForm();
        form.setProductId(20L);

        given(productRepository.findById(20L)).willReturn(Optional.of(product));
        given(wishlistItemRepository.existsByUserIdAndProductId(1L, 20L)).willReturn(true);

        assertThatThrownBy(() -> wishlistService.addToWishlist(form))
                .isInstanceOf(BusinessConflictException.class);
    }

    /**
     * Verifies moveToCart adds the item to cart and removes it from wishlist.
     */
    @Test
    @DisplayName("should move active wishlist item to cart and delete wishlist entry")
    void shouldMoveWishlistItemToCart() {
        WishlistItem item = WishlistItem.builder().id(5L).user(customer).product(product).build();
        CartDto cartDto = CartDto.builder().id(1L).totalItems(1).build();

        given(wishlistItemRepository.findByUserIdAndProductId(1L, 20L)).willReturn(Optional.of(item));
        given(cartServices.addProductToUserCart(customer, product, 1)).willReturn(cartDto);

        ApiResponseDto<CartDto> response = wishlistService.moveToCart(20L);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getTotalItems()).isEqualTo(1);
        then(wishlistItemRepository).should().delete(item);
    }

    /**
     * Verifies moveToCart throws BusinessConflictException if product became inactive.
     */
    @Test
    @DisplayName("should throw BusinessConflictException when moving inactive product to cart")
    void shouldThrowConflictWhenMovingInactiveProductToCart() {
        product.setActive(false);
        WishlistItem item = WishlistItem.builder().id(5L).user(customer).product(product).build();

        given(wishlistItemRepository.findByUserIdAndProductId(1L, 20L)).willReturn(Optional.of(item));

        assertThatThrownBy(() -> wishlistService.moveToCart(20L))
                .isInstanceOf(BusinessConflictException.class)
                .hasMessageContaining("no longer available");

        then(cartServices).should(never()).addProductToUserCart(any(), any(), any(int.class));
    }

    /**
     * Verifies removing a non-existent wishlist item throws ResourceNotFoundException.
     */
    @Test
    @DisplayName("should throw ResourceNotFoundException when removing missing wishlist item")
    void shouldThrowNotFoundWhenRemovingMissingWishlistItem() {
        given(wishlistItemRepository.findByUserIdAndProductId(1L, 999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> wishlistService.removeFromWishlist(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
