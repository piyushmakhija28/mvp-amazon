package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.amazon.mvp.dto.AdminDashboardDto;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.OrderDto;
import com.amazon.mvp.dto.OrderSummaryDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.ProductDto;
import com.amazon.mvp.entity.Category;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import com.amazon.mvp.form.ProductCreateForm;
import com.amazon.mvp.form.ProductUpdateForm;
import com.amazon.mvp.repository.CategoryRepository;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.repository.CodCollectionEventRepository;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.service.OrderServices;
import com.amazon.mvp.service.ProductServices;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Triad unit tests for {@link AdminServicesImpl} covering dashboard KPIs, catalog CRUD, and order fulfillment delegation.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AdminServicesImpl Unit Tests")
class AdminServicesImplUnitTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private CodCollectionEventRepository codCollectionEventRepository;

    @Mock
    private OrderServices orderServices;

    @Mock
    private ProductServices productServices;

    private AdminServicesImpl adminService;
    private Category category;
    private Product product;

    /**
     * Initializes the admin service and sample catalog entities before each test.
     */
    @BeforeEach
    void setUp() {
        adminService = new AdminServicesImpl(
                orderRepository,
                productRepository,
                categoryRepository,
                userRepository,
                paymentTransactionRepository,
                codCollectionEventRepository,
                orderServices,
                productServices,
                0);

        category = Category.builder().id(1L).name("Books").slug("books").build();
        product = Product.builder()
                .id(10L)
                .sku("BOOK-001")
                .title("Clean Code")
                .brand("Prentice Hall")
                .description("Software craftsmanship handbook")
                .price(new BigDecimal("500.00"))
                .mrp(new BigDecimal("700.00"))
                .stockQuantity(20)
                .category(category)
                .active(true)
                .build();
    }

    /**
     * Verifies getDashboardStats aggregates revenue, orders, stock, and user counts, defaulting null revenue to zero.
     */
    @Test
    @DisplayName("should aggregate dashboard KPIs and default null revenue to zero")
    void shouldAggregateDashboardStats() {
        given(paymentTransactionRepository.sumCapturedPayments()).willReturn(null);
        given(orderRepository.count()).willReturn(15L);
        given(orderRepository.countByStatusIn(any())).willReturn(4L);
        given(productRepository.countByActiveTrue()).willReturn(50L);
        given(productRepository.countActiveProductsWithAvailableStockAtMost(4)).willReturn(3L);
        given(userRepository.countByRole(Role.CUSTOMER)).willReturn(12L);

        ApiResponseDto<AdminDashboardDto> response = adminService.getDashboardStats();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getTotalRevenue()).isEqualByComparingTo("0");
        assertThat(response.getData().getTotalOrders()).isEqualTo(15L);
        assertThat(response.getData().getLowStockProducts()).isEqualTo(3L);
    }

    /**
     * Verifies createProduct normalizes SKU to uppercase and returns HTTP 201.
     */
    @Test
    @DisplayName("should create product with normalized uppercase SKU and return 201")
    void shouldCreateProductWithNormalizedSku() {
        ProductCreateForm form = new ProductCreateForm();
        form.setSku(" book-001 ");
        form.setTitle("Clean Code");
        form.setBrand("Prentice Hall");
        form.setDescription("Software craftsmanship handbook");
        form.setPrice(new BigDecimal("500.00"));
        form.setMrp(new BigDecimal("700.00"));
        form.setStockQuantity(20);
        form.setCategoryId(1L);

        given(productRepository.existsBySkuIgnoreCase("BOOK-001")).willReturn(false);
        given(categoryRepository.findById(1L)).willReturn(Optional.of(category));
        given(productRepository.save(any(Product.class))).willReturn(product);

        ApiResponseDto<ProductDto> response = adminService.createProduct(form);

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getData().getSku()).isEqualTo("BOOK-001");
    }

    /**
     * Verifies duplicate SKU on createProduct throws BusinessConflictException.
     */
    @Test
    @DisplayName("should throw BusinessConflictException when SKU already exists")
    void shouldThrowConflictOnDuplicateSku() {
        ProductCreateForm form = new ProductCreateForm();
        form.setSku("book-001");
        given(productRepository.existsBySkuIgnoreCase("BOOK-001")).willReturn(true);

        assertThatThrownBy(() -> adminService.createProduct(form))
                .isInstanceOf(BusinessConflictException.class);
    }

    /**
     * Verifies deleteProduct performs a soft delete by setting active to false.
     */
    @Test
    @DisplayName("should soft-delete product by setting active to false")
    void shouldSoftDeleteProduct() {
        given(productRepository.findById(10L)).willReturn(Optional.of(product));

        ApiResponseDto<Void> response = adminService.deleteProduct(10L);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(product.isActive()).isFalse();
        then(productRepository).should().save(product);
    }

    /**
     * Verifies updating a non-existent product throws ResourceNotFoundException.
     */
    @Test
    @DisplayName("should throw ResourceNotFoundException when updating missing product")
    void shouldThrowNotFoundWhenUpdatingMissingProduct() {
        ProductUpdateForm form = new ProductUpdateForm();
        given(productRepository.findByIdForUpdate(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> adminService.updateProduct(999L, form))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    /**
     * Verifies listOrders filters by status when provided and delegates status updates to OrderServices.
     */
    @Test
    @DisplayName("should list filtered orders and delegate status updates")
    void shouldListFilteredOrdersAndDelegateStatusUpdate() {
        Order order = Order.builder().id(1L).orderNumber("AMZ-1").status(OrderStatus.PAID).build();
        OrderSummaryDto summary = OrderSummaryDto.builder().id(1L).orderNumber("AMZ-1").status(OrderStatus.PAID).build();

        Page<Order> orderPage = new PageImpl<>(List.of(order));
        given(orderRepository.findByStatusOrderByCreatedAtDescIdDesc(any(OrderStatus.class), any(Pageable.class)))
                .willReturn(orderPage);
        given(orderServices.toOrderSummaryDtos(orderPage)).willReturn(new PageImpl<>(List.of(summary)));

        ApiResponseDto<PageResponseDto<OrderSummaryDto>> listResponse = adminService.listOrders(OrderStatus.PAID, 0, 10);

        assertThat(listResponse.getData().getContent()).hasSize(1);

        OrderStatusUpdateForm updateForm = new OrderStatusUpdateForm();
        updateForm.setStatus(OrderStatus.SHIPPED);
        ApiResponseDto<OrderDto> expectedUpdate = ApiResponseDto.ok(OrderDto.builder().status(OrderStatus.SHIPPED).build(), "Updated", 200);
        given(orderServices.updateOrderStatus(1L, updateForm)).willReturn(expectedUpdate);

        ApiResponseDto<OrderDto> updateResponse = adminService.updateOrderStatus(1L, updateForm);
        assertThat(updateResponse.getData().getStatus()).isEqualTo(OrderStatus.SHIPPED);
    }
}
