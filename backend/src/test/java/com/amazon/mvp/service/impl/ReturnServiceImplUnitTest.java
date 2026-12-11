package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.ReturnRequestDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.OrderItem;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.ReturnRequest;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.ReturnStatus;
import com.amazon.mvp.enums.ReturnType;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.form.ReturnDecisionForm;
import com.amazon.mvp.form.ReturnRequestCreateForm;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.ReturnRequestRepository;
import com.amazon.mvp.security.CustomUserDetails;
import com.amazon.mvp.service.OrderNotificationService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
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
 * Triad unit tests for {@link ReturnServiceImpl}.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ReturnServiceImpl Unit Tests")
class ReturnServiceImplUnitTest {

    @Mock
    private ReturnRequestRepository returnRequestRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OrderNotificationService orderNotificationService;

    private ReturnServiceImpl returnService;
    private User customer;
    private User admin;
    private Product product;
    private OrderItem orderItem;
    private Order deliveredOrder;

    @BeforeEach
    void setUp() {
        returnService = new ReturnServiceImpl(
                returnRequestRepository, orderRepository, productRepository, orderNotificationService);
        customer = User.builder().id(1L).fullName("Priya").email("priya@example.com").role(Role.CUSTOMER).enabled(true).build();
        admin = User.builder().id(2L).fullName("Admin").email("admin@example.com").role(Role.ADMIN).enabled(true).build();
        product = Product.builder().id(10L).sku("SKU-10").title("Headphones").stockQuantity(5).build();
        orderItem = OrderItem.builder()
                .id(100L)
                .product(product)
                .productTitle("Headphones")
                .sku("SKU-10")
                .quantity(2)
                .lineTotal(new BigDecimal("2360.00"))
                .build();
        deliveredOrder = Order.builder()
                .id(50L)
                .orderNumber("ORD-50")
                .user(customer)
                .status(OrderStatus.DELIVERED)
                .grandTotal(new BigDecimal("2360.00"))
                .deliveredAt(LocalDateTime.now().minusDays(2))
                .items(List.of(orderItem))
                .build();
        orderItem.setOrder(deliveredOrder);

        CustomUserDetails details = new CustomUserDetails(customer);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Verifies partial return request calculates proportional refund and returns HTTP 201.
     */
    @Test
    @DisplayName("should create partial return request with proportional refund")
    void shouldCreatePartialReturnRequest() {
        ReturnRequestCreateForm.ReturnLineItemForm line = new ReturnRequestCreateForm.ReturnLineItemForm();
        line.setOrderItemId(100L);
        line.setQuantity(1);
        ReturnRequestCreateForm form = new ReturnRequestCreateForm();
        form.setReturnType(ReturnType.REFUND);
        form.setReason("Left earcup static");
        form.setItems(List.of(line));

        given(orderRepository.findByIdForUpdate(50L)).willReturn(Optional.of(deliveredOrder));
        given(returnRequestRepository.sumActiveReturnedQuantityByOrderItemId(100L)).willReturn(0);
        given(returnRequestRepository.sumCommittedRefundAmountByOrderId(50L)).willReturn(BigDecimal.ZERO);
        given(returnRequestRepository.save(any(ReturnRequest.class))).willAnswer(inv -> {
            ReturnRequest r = inv.getArgument(0);
            r.setId(77L);
            return r;
        });

        ApiResponseDto<ReturnRequestDto> response = returnService.createReturnRequest(50L, form);

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getData().getRefundAmount()).isEqualByComparingTo("1180.00");
        assertThat(response.getData().getStatus()).isEqualTo(ReturnStatus.REQUESTED);
        then(orderNotificationService).should().notifyOrderEvent(any(), any(), any(), any());
    }

    /**
     * Verifies over-returning beyond purchased quantity throws BusinessConflictException.
     */
    @Test
    @DisplayName("should reject return quantity exceeding remaining eligible quantity")
    void shouldRejectOverReturn() {
        ReturnRequestCreateForm.ReturnLineItemForm line = new ReturnRequestCreateForm.ReturnLineItemForm();
        line.setOrderItemId(100L);
        line.setQuantity(2);
        ReturnRequestCreateForm form = new ReturnRequestCreateForm();
        form.setReturnType(ReturnType.REFUND);
        form.setReason("Damaged box");
        form.setItems(List.of(line));

        given(orderRepository.findByIdForUpdate(50L)).willReturn(Optional.of(deliveredOrder));
        given(returnRequestRepository.sumActiveReturnedQuantityByOrderItemId(100L)).willReturn(1);

        assertThatThrownBy(() -> returnService.createReturnRequest(50L, form))
                .isInstanceOf(BusinessConflictException.class)
                .hasMessageContaining("exceeds remaining eligible quantity");
    }

    /**
     * Verifies receiving an approved return with restock=true increments product stock atomically.
     */
    @Test
    @DisplayName("should restock product inventory when admin marks approved return as RECEIVED")
    void shouldRestockOnReceived() {
        CustomUserDetails adminDetails = new CustomUserDetails(admin);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(adminDetails, null, adminDetails.getAuthorities()));

        ReturnRequest request = ReturnRequest.builder()
                .id(77L)
                .returnNumber("RET-20261211-ABC123")
                .order(deliveredOrder)
                .user(customer)
                .returnType(ReturnType.REFUND)
                .status(ReturnStatus.APPROVED)
                .reason("Defective")
                .build();
        request.addItem(com.amazon.mvp.entity.ReturnRequestItem.builder()
                .orderItem(orderItem)
                .quantity(1)
                .refundAmount(new BigDecimal("1180.00"))
                .build());

        ReturnDecisionForm decision = new ReturnDecisionForm();
        decision.setStatus(ReturnStatus.RECEIVED);
        decision.setRestock(true);
        decision.setAdminNote("Item inspected and restocked");

        given(returnRequestRepository.findByIdForUpdate(77L)).willReturn(Optional.of(request));
        given(productRepository.findByIdForUpdate(10L)).willReturn(Optional.of(product));
        given(returnRequestRepository.save(any(ReturnRequest.class))).willAnswer(inv -> inv.getArgument(0));

        ApiResponseDto<ReturnRequestDto> response = returnService.processReturnDecision(77L, decision);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().isRestocked()).isTrue();
        assertThat(product.getStockQuantity()).isEqualTo(6);
    }
}
