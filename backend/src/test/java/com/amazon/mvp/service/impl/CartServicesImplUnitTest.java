package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.lenient;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CartDto;
import com.amazon.mvp.entity.CartItem;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.CartAddForm;
import com.amazon.mvp.form.CartMergeForm;
import com.amazon.mvp.form.CartMergeItemForm;
import com.amazon.mvp.form.CartUpdateForm;
import com.amazon.mvp.repository.CartItemRepository;
import com.amazon.mvp.repository.CartMergeReceiptRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.CustomUserDetails;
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
 * Triad unit tests for {@link CartServicesImpl} covering cart item upsert, GST calculations, and stock limits.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CartServicesImpl Unit Tests")
class CartServicesImplUnitTest {

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CartMergeReceiptRepository mergeReceiptRepository;

    private CartServicesImpl cartService;
    private User customer;
    private Product product;

    /**
     * Initializes the cart service, authenticated customer, and sample product before each test.
     */
    @BeforeEach
    void setUp() {
        cartService = new CartServicesImpl(cartItemRepository, productRepository, userRepository, mergeReceiptRepository);
        customer = User.builder().id(1L).fullName("Rohan Verma").email("rohan@example.com").role(Role.CUSTOMER).enabled(true).build();
        lenient().when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(customer));
        product = Product.builder()
                .id(10L)
                .title("Mechanical Keyboard")
                .price(new BigDecimal("1000.00"))
                .stockQuantity(25)
                .active(true)
                .build();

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
     * Verifies getCart computes subtotal, 18% GST, and grand total accurately.
     */
    @Test
    @DisplayName("should calculate subtotal, 18% GST, and grand total on getCart")
    void shouldCalculateCartTotalsAccurately() {
        CartItem item = CartItem.builder().id(1L).user(customer).product(product).quantity(2).build();
        given(cartItemRepository.findByUserIdOrderByCreatedAtAsc(1L)).willReturn(List.of(item));

        ApiResponseDto<CartDto> response = cartService.getCart();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getTotalItems()).isEqualTo(2);
        assertThat(response.getData().getSubtotal()).isEqualByComparingTo("2000.00");
        assertThat(response.getData().getEstimatedGst()).isEqualByComparingTo("360.00");
        assertThat(response.getData().getGrandTotal()).isEqualByComparingTo("2360.00");
    }

    /** Verifies an empty cart has no delivery charge or payable balance. */
    @Test
    @DisplayName("should return zero totals and no delivery fee for an empty cart")
    void shouldReturnZeroTotalsForEmptyCart() {
        given(cartItemRepository.findByUserIdOrderByCreatedAtAsc(1L)).willReturn(List.of());

        CartDto cart = cartService.getCart().getData();

        assertThat(cart.getTotalItems()).isZero();
        assertThat(cart.getSubtotal()).isEqualByComparingTo("0.00");
        assertThat(cart.getEstimatedGst()).isEqualByComparingTo("0.00");
        assertThat(cart.getDeliveryFee()).isEqualByComparingTo("0.00");
        assertThat(cart.getGrandTotal()).isEqualByComparingTo("0.00");
    }

    /** Verifies the standard delivery fee is retained for a non-empty cart below the free-shipping threshold. */
    @Test
    @DisplayName("should charge delivery only for a non-empty cart below the free-shipping threshold")
    void shouldChargeDeliveryForNonEmptyCartBelowThreshold() {
        product.setPrice(new BigDecimal("100.00"));
        CartItem item = CartItem.builder().id(2L).user(customer).product(product).quantity(1).build();
        given(cartItemRepository.findByUserIdOrderByCreatedAtAsc(1L)).willReturn(List.of(item));

        CartDto cart = cartService.getCart().getData();

        assertThat(cart.getSubtotal()).isEqualByComparingTo("100.00");
        assertThat(cart.getDeliveryFee()).isEqualByComparingTo("49.00");
        assertThat(cart.getGrandTotal()).isEqualByComparingTo("167.00");
    }

    /**
     * Verifies guest cart merge combines existing quantities without exceeding the shared per-item limit.
     */
    @Test
    @DisplayName("should merge guest quantities up to the per-item limit")
    void shouldMergeGuestCartWithQuantityLimit() {
        CartItem existing = CartItem.builder().id(1L).user(customer).product(product).quantity(18).build();
        CartMergeItemForm mergeItem = new CartMergeItemForm();
        mergeItem.setProductId(10L);
        mergeItem.setQuantity(10);
        CartMergeForm form = new CartMergeForm();
        form.setItems(List.of(mergeItem));

        given(productRepository.findById(10L)).willReturn(Optional.of(product));
        given(cartItemRepository.findByUserIdAndProductId(1L, 10L)).willReturn(Optional.of(existing));
        given(cartItemRepository.findByUserIdOrderByCreatedAtAsc(1L)).willReturn(List.of(existing));

        ApiResponseDto<CartDto> response = cartService.mergeGuestCart(form);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(existing.getQuantity()).isEqualTo(20);
        assertThat(response.getData().getTotalItems()).isEqualTo(20);
        then(cartItemRepository).should().save(existing);
    }

    /**
     * Verifies addItem creates a new cart item and returns HTTP 201.
     */
    @Test
    @DisplayName("should add new item to cart and return 201")
    void shouldAddItemToCart() {
        CartAddForm form = new CartAddForm();
        form.setProductId(10L);
        form.setQuantity(3);

        CartItem savedItem = CartItem.builder().id(5L).user(customer).product(product).quantity(3).build();
        given(productRepository.findById(10L)).willReturn(Optional.of(product));
        given(cartItemRepository.findByUserIdAndProductId(1L, 10L)).willReturn(Optional.empty());
        given(cartItemRepository.findByUserIdOrderByCreatedAtAsc(1L)).willReturn(List.of(savedItem));

        ApiResponseDto<CartDto> response = cartService.addItem(form);

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getData().getTotalItems()).isEqualTo(3);
        then(cartItemRepository).should().save(any(CartItem.class));
    }

    /**
     * Verifies adding beyond MAX_ITEM_QUANTITY (20) throws BusinessConflictException.
     */
    @Test
    @DisplayName("should throw BusinessConflictException when combined quantity exceeds 20")
    void shouldThrowConflictWhenQuantityExceedsMaxLimit() {
        CartAddForm form = new CartAddForm();
        form.setProductId(10L);
        form.setQuantity(5);

        CartItem existing = CartItem.builder().id(5L).user(customer).product(product).quantity(18).build();
        given(productRepository.findById(10L)).willReturn(Optional.of(product));
        given(cartItemRepository.findByUserIdAndProductId(1L, 10L)).willReturn(Optional.of(existing));

        assertThatThrownBy(() -> cartService.addItem(form))
                .isInstanceOf(BusinessConflictException.class)
                .hasMessageContaining("Maximum allowed quantity");
    }

    /**
     * Verifies adding more than available stock throws BusinessConflictException.
     */
    @Test
    @DisplayName("should throw BusinessConflictException when requested quantity exceeds stock")
    void shouldThrowConflictWhenStockInsufficient() {
        product.setStockQuantity(2);
        CartAddForm form = new CartAddForm();
        form.setProductId(10L);
        form.setQuantity(4);

        given(productRepository.findById(10L)).willReturn(Optional.of(product));
        given(cartItemRepository.findByUserIdAndProductId(1L, 10L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.addItem(form))
                .isInstanceOf(BusinessConflictException.class)
                .hasMessageContaining("Insufficient stock");
    }

    /**
     * Verifies updating a non-existent cart item throws ResourceNotFoundException.
     */
    @Test
    @DisplayName("should throw ResourceNotFoundException when updating missing cart item")
    void shouldThrowNotFoundOnUpdateMissingItem() {
        CartUpdateForm form = new CartUpdateForm();
        form.setQuantity(2);

        given(cartItemRepository.findByIdAndUserId(999L, 1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> cartService.updateItem(999L, form))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    /**
     * Verifies removeItem deletes the item and flushes before rebuilding the cart DTO.
     */
    @Test
    @DisplayName("should remove cart item and return empty cart totals")
    void shouldRemoveCartItem() {
        CartItem item = CartItem.builder().id(5L).user(customer).product(product).quantity(1).build();
        given(cartItemRepository.findByIdAndUserId(5L, 1L)).willReturn(Optional.of(item));
        given(cartItemRepository.findByUserIdOrderByCreatedAtAsc(1L)).willReturn(List.of());

        ApiResponseDto<CartDto> response = cartService.removeItem(5L);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getTotalItems()).isZero();
        then(cartItemRepository).should().delete(item);
        then(cartItemRepository).should().flush();
    }

    /**
     * Verifies clearCart delegates deletion by userId and returns HTTP 200.
     */
    @Test
    @DisplayName("should clear all items for current user")
    void shouldClearCart() {
        ApiResponseDto<Void> response = cartService.clearCart();

        assertThat(response.getStatus()).isEqualTo(200);
        then(cartItemRepository).should().deleteByUserId(1L);
    }
}
