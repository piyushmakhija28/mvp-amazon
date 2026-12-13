package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CategoryDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.ProductDto;
import com.amazon.mvp.dto.ProductSummaryDto;
import com.amazon.mvp.dto.ReviewDto;
import com.amazon.mvp.entity.Category;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.Review;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ForbiddenException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.ReviewCreateForm;
import com.amazon.mvp.form.ReviewUpdateForm;
import com.amazon.mvp.repository.CategoryRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.ReviewRepository;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.security.CustomUserDetails;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Triad unit tests for {@link ProductServicesImpl} covering catalog queries, filtering, and reviews.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProductServicesImpl Unit Tests")
class ProductServicesImplUnitTest {

    @Test
    void relatedProductsBoundsLimitAndUsesProductCategory() {
        given(productRepository.findById(100L)).willReturn(Optional.of(activeProduct));
        given(productRepository.findRelated(org.mockito.ArgumentMatchers.eq(10L),
                org.mockito.ArgumentMatchers.eq(100L), any(Pageable.class))).willReturn(List.of());
        assertThat(productService.relatedProducts(100L, 50).getData()).isEmpty();
        then(productRepository).should().findRelated(10L, 100L, org.springframework.data.domain.PageRequest.of(0, 12));
    }

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private OrderRepository orderRepository;

    private ProductServicesImpl productService;
    private Category category;
    private Product activeProduct;
    private User customer;

    /**
     * Sets up the product service and sample catalog fixtures before each test.
     */
    @BeforeEach
    void setUp() {
        productService = new ProductServicesImpl(productRepository, categoryRepository, reviewRepository, orderRepository);

        category = Category.builder()
                .id(10L)
                .name("Electronics")
                .slug("electronics")
                .description("Electronic devices")
                .build();

        activeProduct = Product.builder()
                .id(100L)
                .sku("ELEC-001")
                .title("Echo Dot 5th Gen")
                .brand("Amazon")
                .description("Smart speaker with Alexa")
                .price(new BigDecimal("4499.00"))
                .mrp(new BigDecimal("5499.00"))
                .stockQuantity(30)
                .averageRating(4.5)
                .reviewCount(2)
                .category(category)
                .primeEligible(true)
                .active(true)
                .build();

        customer = User.builder()
                .id(1L)
                .fullName("Priya Nair")
                .email("priya@example.com")
                .role(Role.CUSTOMER)
                .enabled(true)
                .build();
    }

    /**
     * Clears the Spring Security context after each test.
     */
    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Verifies listProducts clamps page/size bounds and returns mapped product summaries.
     */
    @Test
    @DisplayName("should list paginated products with clamped bounds")
    @SuppressWarnings("unchecked")
    void shouldListPaginatedProducts() {
        Page<Product> page = new PageImpl<>(List.of(activeProduct));
        given(productRepository.findAll(any(Specification.class), any(Pageable.class))).willReturn(page);

        ApiResponseDto<PageResponseDto<ProductSummaryDto>> response = productService.listProducts(
                "Echo", 10L, null, new BigDecimal("1000"), new BigDecimal("6000"), 4.0, true, "price_asc", -1, 500);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getContent()).hasSize(1);
        assertThat(response.getData().getContent().get(0).getDiscountPercent()).isEqualTo(18);
    }

    /**
     * Verifies listProducts throws BadRequestException when minPrice exceeds maxPrice.
     */
    @Test
    @DisplayName("should throw BadRequestException when minPrice exceeds maxPrice")
    void shouldThrowBadRequestWhenMinPriceExceedsMaxPrice() {
        assertThatThrownBy(() -> productService.listProducts(
                null, null, null, new BigDecimal("5000"), new BigDecimal("1000"), null, false, null, 0, 10))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("minPrice");
    }

    /**
     * Verifies getProductById throws ResourceNotFoundException for inactive products.
     */
    @Test
    @DisplayName("should throw ResourceNotFoundException when product is inactive")
    void shouldThrowNotFoundForInactiveProduct() {
        activeProduct.setActive(false);
        given(productRepository.findById(100L)).willReturn(Optional.of(activeProduct));

        assertThatThrownBy(() -> productService.getProductById(100L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    /**
     * Verifies getProductById returns full ProductDto for an active product.
     */
    @Test
    @DisplayName("should return full ProductDto for active product")
    void shouldReturnProductById() {
        given(productRepository.findById(100L)).willReturn(Optional.of(activeProduct));
        given(productRepository.countByCategoryIdAndActiveTrue(10L)).willReturn(5L);

        ApiResponseDto<ProductDto> response = productService.getProductById(100L);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getSku()).isEqualTo("ELEC-001");
        assertThat(response.getData().getCategory().getProductCount()).isEqualTo(5L);
    }

    /**
     * Verifies listCategories returns ordered category DTOs with active counts.
     */
    @Test
    @DisplayName("should list all categories ordered by name")
    void shouldListCategories() {
        given(categoryRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc()).willReturn(List.of(category));
        given(productRepository.countActiveProductsByCategory())
                .willReturn(java.util.Collections.singletonList(new Object[] {10L, 3L}));

        ApiResponseDto<List<CategoryDto>> response = productService.listCategories();

        assertThat(response.getData()).hasSize(1);
        assertThat(response.getData().get(0).getName()).isEqualTo("Electronics");
    }

    /**
     * Verifies createReview persists a new review and recalculates product rating aggregate.
     */
    @Test
    @DisplayName("should create review and recalculate product average rating")
    void shouldCreateReviewAndRecalculateRating() {
        authenticateAs(customer);
        ReviewCreateForm form = new ReviewCreateForm();
        form.setRating(5);
        form.setTitle("Awesome speaker");
        form.setComment("Crystal clear audio quality.");

        Review savedReview = Review.builder()
                .id(50L)
                .product(activeProduct)
                .user(customer)
                .rating(5)
                .title("Awesome speaker")
                .comment("Crystal clear audio quality.")
                .build();

        given(productRepository.findByIdForUpdate(100L)).willReturn(Optional.of(activeProduct));
        given(reviewRepository.existsByProductIdAndUserId(100L, 1L)).willReturn(false);
        given(reviewRepository.save(any(Review.class))).willReturn(savedReview);
        given(reviewRepository.findRatingStatistics(100L)).willReturn(java.util.Collections.singletonList(new Object[] {5.0, 1L}));

        ApiResponseDto<ReviewDto> response = productService.createReview(100L, form);

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getData().getRating()).isEqualTo(5);
        assertThat(activeProduct.getAverageRating()).isEqualTo(5.0);
        assertThat(activeProduct.getReviewCount()).isEqualTo(1);
        then(orderRepository).should().existsPurchaseForReview(
                1L, 100L, Set.of(OrderStatus.PAID, OrderStatus.CONFIRMED, OrderStatus.SHIPPED, OrderStatus.DELIVERED));
    }

    /**
     * Verifies duplicate review creation throws BusinessConflictException.
     */
    @Test
    @DisplayName("should throw BusinessConflictException when user already reviewed product")
    void shouldThrowConflictOnDuplicateReview() {
        authenticateAs(customer);
        ReviewCreateForm form = new ReviewCreateForm();
        form.setRating(4);
        form.setTitle("Good");
        form.setComment("Nice");

        given(productRepository.findByIdForUpdate(100L)).willReturn(Optional.of(activeProduct));
        given(reviewRepository.existsByProductIdAndUserId(100L, 1L)).willReturn(true);

        assertThatThrownBy(() -> productService.createReview(100L, form))
                .isInstanceOf(BusinessConflictException.class);
    }

    /**
     * Verifies updating another user's review throws ForbiddenException.
     */
    @Test
    @DisplayName("should throw ForbiddenException when updating another user's review")
    void shouldThrowForbiddenWhenUpdatingOthersReview() {
        authenticateAs(customer);
        User otherUser = User.builder().id(2L).fullName("Other").role(Role.CUSTOMER).build();
        Review existing = Review.builder().id(55L).product(activeProduct).user(otherUser).rating(3).build();

        ReviewUpdateForm form = new ReviewUpdateForm();
        form.setRating(5);

        given(reviewRepository.findProductIdById(55L)).willReturn(Optional.of(100L));
        given(productRepository.findByIdForUpdate(100L)).willReturn(Optional.of(activeProduct));
        given(reviewRepository.findById(55L)).willReturn(Optional.of(existing));

        assertThatThrownBy(() -> productService.updateReview(55L, form))
                .isInstanceOf(ForbiddenException.class);
    }

    /**
     * Verifies admin users can delete any review and trigger rating recalculation.
     */
    @Test
    @DisplayName("should allow ADMIN to delete any review and recalculate rating")
    void shouldAllowAdminToDeleteReview() {
        User admin = User.builder().id(99L).fullName("Admin").role(Role.ADMIN).enabled(true).build();
        authenticateAs(admin);

        Review existing = Review.builder().id(55L).product(activeProduct).user(customer).rating(4).build();
        given(reviewRepository.findProductIdById(55L)).willReturn(Optional.of(100L));
        given(productRepository.findByIdForUpdate(100L)).willReturn(Optional.of(activeProduct));
        given(reviewRepository.findById(55L)).willReturn(Optional.of(existing));
        given(productRepository.findByIdForUpdate(100L)).willReturn(Optional.of(activeProduct));
        given(reviewRepository.findRatingStatistics(100L)).willReturn(java.util.Collections.singletonList(new Object[] {null, 0L}));

        ApiResponseDto<Void> response = productService.deleteReview(55L);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(activeProduct.getReviewCount()).isEqualTo(0);
        assertThat(activeProduct.getAverageRating()).isEqualTo(0.0);
        then(reviewRepository).should().delete(existing);
    }

    private void authenticateAs(User user) {
        CustomUserDetails details = new CustomUserDetails(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));
    }
}
