package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.never;
import static org.mockito.BDDMockito.then;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.OrderDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.OrderItem;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import com.amazon.mvp.repository.CouponRedemptionRepository;
import com.amazon.mvp.repository.CouponRepository;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.AddressRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.repository.OrderTimelineRepository;
import com.amazon.mvp.security.CustomUserDetails;
import com.amazon.mvp.service.OrderNotificationService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Triad unit tests for {@link OrderServicesImpl} covering order creation, GST/shipping math, cancellation, and status transitions.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OrderServicesImpl Unit Tests")
class OrderServicesImplUnitTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private PaymentTransactionRepository paymentTransactionRepository;

    @Mock
    private AddressRepository addressRepository;

    @Mock
    private OrderTimelineRepository orderTimelineRepository;

    @Mock
    private InventoryReservationService inventoryReservationService;

    @Mock
    private OrderNotificationService orderNotificationService;

    @Mock
    private CouponRepository couponRepository;

    @Mock
    private CouponRedemptionRepository couponRedemptionRepository;

    private OrderServicesImpl orderService;
    private User customer;
    private Product product;

    /**
     * Initializes the order service, authenticated customer, and sample product before each test.
     */
    @BeforeEach
    void setUp() {
        orderService = new OrderServicesImpl(orderRepository, productRepository, paymentTransactionRepository, addressRepository,
                orderTimelineRepository,
                new IndianGstCalculator("29AABCA1234F1Z5"), inventoryReservationService, orderNotificationService,
                couponRepository, couponRedemptionRepository, 0, 15, false);
        customer = User.builder().id(1L).fullName("Neha").email("neha@example.com").role(Role.CUSTOMER).enabled(true).build();
        product = Product.builder()
                .id(10L)
                .sku("SKU-10")
                .title("USB-C Hub")
                .price(new BigDecimal("1000.00"))
                .stockQuantity(10)
                .active(true)
                .hsnCode("84718000")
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
     * Verifies an inter-state order computes IGST and zero shipping fee above the free-shipping threshold.
     */
    @Test
    @DisplayName("should create an inter-state order with IGST and free shipping above threshold")
    void shouldCreateOrderWithGstAndFreeShipping() {
        OrderCreateForm.OrderItemForm itemForm = new OrderCreateForm.OrderItemForm();
        itemForm.setProductId(10L);
        itemForm.setQuantity(1);

        OrderCreateForm form = new OrderCreateForm();
        form.setShippingFullName("Neha");
        form.setShippingPhone("9876543210");
        form.setShippingLine1("12 Park Street");
        form.setShippingCity("Kolkata");
        form.setShippingState("West Bengal");
        form.setShippingPostalCode("700016");
        form.setShippingCountry("India");
        form.setItems(List.of(itemForm));

        given(productRepository.findById(10L)).willReturn(Optional.of(product));
        given(orderRepository.save(any(Order.class))).willAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(501L);
            return o;
        });

        ApiResponseDto<OrderDto> response = orderService.createOrder(form);

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getData().getSubtotal()).isEqualByComparingTo("1000.00");
        assertThat(response.getData().getCgstAmount()).isEqualByComparingTo("0.00");
        assertThat(response.getData().getSgstAmount()).isEqualByComparingTo("0.00");
        assertThat(response.getData().getIgstAmount()).isEqualByComparingTo("180.00");
        assertThat(response.getData().getItems().getFirst().getHsnCode()).isEqualTo("84718000");
        assertThat(response.getData().getItems().getFirst().getGstRatePercent()).isEqualByComparingTo("18.00");
        assertThat(response.getData().getItems().getFirst().getIgstRatePercent()).isEqualByComparingTo("18.00");
        assertThat(response.getData().getShippingFee()).isEqualByComparingTo("0.00");
        assertThat(response.getData().getGrandTotal()).isEqualByComparingTo("1180.00");
    }

    /**
     * Verifies order creation below free-shipping threshold applies standard INR 49 shipping fee.
     */
    @Test
    @DisplayName("should apply INR 49 shipping fee when subtotal is below 499")
    void shouldApplyStandardShippingFeeBelowThreshold() {
        product.setPrice(new BigDecimal("200.00"));
        OrderCreateForm.OrderItemForm itemForm = new OrderCreateForm.OrderItemForm();
        itemForm.setProductId(10L);
        itemForm.setQuantity(1);

        OrderCreateForm form = new OrderCreateForm();
        form.setShippingFullName("Neha");
        form.setShippingPhone("9876543210");
        form.setShippingLine1("12 Park Street");
        form.setShippingCity("Kolkata");
        form.setShippingState("West Bengal");
        form.setShippingPostalCode("700016");
        form.setShippingCountry("India");
        form.setItems(List.of(itemForm));

        given(productRepository.findById(10L)).willReturn(Optional.of(product));
        given(orderRepository.save(any(Order.class))).willAnswer(inv -> inv.getArgument(0));

        ApiResponseDto<OrderDto> response = orderService.createOrder(form);

        assertThat(response.getData().getShippingFee()).isEqualByComparingTo("49.00");
        assertThat(response.getData().getGrandTotal()).isEqualByComparingTo("285.00");
    }

    /** Verifies the free-shipping comparison immediately below and exactly at the documented INR 499 boundary. */
    @ParameterizedTest
    @CsvSource({"498.00,49.00", "499.00,0.00"})
    @DisplayName("should apply shipping fee only below the INR 499 threshold")
    void shouldApplyShippingFeeAtBoundary(String subtotal, String expectedShipping) {
        product.setPrice(new BigDecimal(subtotal));
        OrderCreateForm.OrderItemForm itemForm = new OrderCreateForm.OrderItemForm();
        itemForm.setProductId(10L);
        itemForm.setQuantity(1);
        OrderCreateForm form = new OrderCreateForm();
        form.setShippingFullName("Neha");
        form.setShippingPhone("9876543210");
        form.setShippingLine1("12 Park Street");
        form.setShippingCity("Kolkata");
        form.setShippingState("West Bengal");
        form.setShippingPostalCode("700016");
        form.setShippingCountry("India");
        form.setItems(List.of(itemForm));
        given(productRepository.findById(10L)).willReturn(Optional.of(product));
        given(orderRepository.save(any(Order.class))).willAnswer(inv -> inv.getArgument(0));

        ApiResponseDto<OrderDto> response = orderService.createOrder(form);

        assertThat(response.getData().getSubtotal()).isEqualByComparingTo(subtotal);
        assertThat(response.getData().getShippingFee()).isEqualByComparingTo(expectedShipping);
        assertThat(response.getData().getIgstAmount()).isEqualByComparingTo(new BigDecimal(subtotal)
                .multiply(new BigDecimal("0.18")).setScale(2));
    }

    /**
     * Verifies cancelling a PAID order restores product inventory and sets status to CANCELLED.
     */
    @Test
    @DisplayName("should restore product stock when cancelling a PAID order")
    void shouldRestoreStockOnCancelPaidOrder() {
        OrderItem item = OrderItem.builder().id(1L).product(product).quantity(3).build();
        Order order = Order.builder()
                .id(501L)
                .orderNumber("AMZ-2026-001")
                .user(customer)
                .status(OrderStatus.PAID)
                .items(new ArrayList<>(List.of(item)))
                .build();

        given(orderRepository.findByIdAndUserIdForUpdate(501L, 1L)).willReturn(Optional.of(order));
        given(orderRepository.save(order)).willReturn(order);
        given(paymentTransactionRepository.findByOrderIdAndStatusInForUpdate(
                org.mockito.ArgumentMatchers.eq(501L), any())).willReturn(List.of());

        ApiResponseDto<OrderDto> response = orderService.cancelOrder(501L);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getStatus()).isEqualTo(OrderStatus.CANCELLED);
        then(inventoryReservationService).should().releaseOrRestock(org.mockito.ArgumentMatchers.eq(order), any());
    }

    /**
     * Verifies cancelling a SHIPPED order throws BusinessConflictException.
     */
    @Test
    @DisplayName("should throw BusinessConflictException when cancelling a SHIPPED order")
    void shouldThrowConflictWhenCancellingShippedOrder() {
        Order order = Order.builder().id(501L).user(customer).status(OrderStatus.SHIPPED).items(List.of()).build();
        given(orderRepository.findByIdAndUserIdForUpdate(501L, 1L)).willReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.cancelOrder(501L))
                .isInstanceOf(BusinessConflictException.class);
    }

    /**
     * Verifies updating status from a terminal state throws BusinessConflictException.
     */
    @Test
    @DisplayName("should throw BusinessConflictException when transitioning from terminal status")
    void shouldThrowConflictOnTerminalStatusTransition() {
        Order order = Order.builder().id(501L).user(customer).status(OrderStatus.DELIVERED).items(List.of()).build();
        OrderStatusUpdateForm form = new OrderStatusUpdateForm();
        form.setStatus(OrderStatus.SHIPPED);

        given(orderRepository.findByIdForUpdate(501L)).willReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.updateOrderStatus(501L, form))
                .isInstanceOf(BusinessConflictException.class);
    }

    @ParameterizedTest
    @CsvSource({
        "PAYMENT_PENDING,SHIPPED",
        "PAID,DELIVERED",
        "CONFIRMED,PAID",
        "SHIPPED,CANCELLED",
        "PLACED,PAID"
    })
    @DisplayName("should reject unsupported order lifecycle transitions")
    void shouldRejectUnsupportedOrderTransitions(String current, String target) {
        Order order = Order.builder().id(501L).user(customer)
                .status(OrderStatus.valueOf(current)).items(List.of()).build();
        OrderStatusUpdateForm form = new OrderStatusUpdateForm();
        form.setStatus(OrderStatus.valueOf(target));
        given(orderRepository.findByIdForUpdate(501L)).willReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.updateOrderStatus(501L, form))
                .isInstanceOf(BusinessConflictException.class)
                .hasMessageContaining("Invalid order status transition");
        then(orderRepository).should(never()).save(any(Order.class));
        then(productRepository).shouldHaveNoInteractions();
    }

    /**
     * Verifies non-positive order IDs throw BadRequestException.
     */
    @Test
    @DisplayName("should throw BadRequestException for non-positive order ID")
    void shouldThrowBadRequestForInvalidOrderId() {
        assertThatThrownBy(() -> orderService.getOrderEntityForUser(0L, customer))
                .isInstanceOf(BadRequestException.class);
    }

    /**
     * Verifies shipping an order persists carrier/tracking metadata, sets shippedAt, and emits ORDER_SHIPPED notification.
     */
    @Test
    @DisplayName("should record shipment tracking details and notify customer when status becomes SHIPPED")
    void shouldRecordTrackingAndNotifyOnShipped() {
        Order order = Order.builder()
                .id(502L)
                .orderNumber("ORD-2026-00502")
                .user(customer)
                .status(OrderStatus.CONFIRMED)
                .items(List.of())
                .build();
        OrderStatusUpdateForm form = new OrderStatusUpdateForm();
        form.setStatus(OrderStatus.SHIPPED);
        form.setShippingCarrier("BlueDart");
        form.setTrackingNumber("BD987654321");
        form.setTrackingUrl("https://track.bluedart.example/BD987654321");

        given(orderRepository.findByIdForUpdate(502L)).willReturn(Optional.of(order));
        given(orderRepository.save(any(Order.class))).willAnswer(invocation -> invocation.getArgument(0));
        given(orderTimelineRepository.findByOrderIdOrderByChangedAtAscIdAsc(502L)).willReturn(List.of());

        ApiResponseDto<OrderDto> response = orderService.updateOrderStatus(502L, form);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getShippingCarrier()).isEqualTo("BlueDart");
        assertThat(response.getData().getTrackingNumber()).isEqualTo("BD987654321");
        assertThat(response.getData().getTrackingUrl()).isEqualTo("https://track.bluedart.example/BD987654321");
        assertThat(response.getData().getShippedAt()).isNotNull();
        then(orderNotificationService).should().notifyOrderEvent(
                any(Order.class),
                org.mockito.ArgumentMatchers.eq("ORDER_SHIPPED"),
                org.mockito.ArgumentMatchers.contains("ORD-2026-00502"),
                org.mockito.ArgumentMatchers.contains("BD987654321"));
    }

    /**
     * Verifies delivering an order sets deliveredAt and emits ORDER_DELIVERED notification.
     */
    @Test
    @DisplayName("should set deliveredAt and notify customer when status becomes DELIVERED")
    void shouldSetDeliveredAtAndNotifyOnDelivered() {
        Order order = Order.builder()
                .id(503L)
                .orderNumber("ORD-2026-00503")
                .user(customer)
                .status(OrderStatus.SHIPPED)
                .items(List.of())
                .build();
        OrderStatusUpdateForm form = new OrderStatusUpdateForm();
        form.setStatus(OrderStatus.DELIVERED);

        given(orderRepository.findByIdForUpdate(503L)).willReturn(Optional.of(order));
        given(orderRepository.save(any(Order.class))).willAnswer(invocation -> invocation.getArgument(0));
        given(orderTimelineRepository.findByOrderIdOrderByChangedAtAscIdAsc(503L)).willReturn(List.of());

        ApiResponseDto<OrderDto> response = orderService.updateOrderStatus(503L, form);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getDeliveredAt()).isNotNull();
        then(orderNotificationService).should().notifyOrderEvent(
                any(Order.class),
                org.mockito.ArgumentMatchers.eq("ORDER_DELIVERED"),
                org.mockito.ArgumentMatchers.contains("ORD-2026-00503"),
                org.mockito.ArgumentMatchers.contains("delivered"));
    }
}
