package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.lenient;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.PaymentDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.OrderItem;
import com.amazon.mvp.entity.PaymentTransaction;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.PaymentMethod;
import com.amazon.mvp.enums.PaymentStatus;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ForbiddenException;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.form.PaymentVerifyForm;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.CartItemRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.CustomUserDetails;
import com.amazon.mvp.service.OtpDeliveryService;
import com.amazon.mvp.service.OtpDeliveryRequest;
import com.amazon.mvp.enums.OtpDeliveryReferenceType;
import com.amazon.mvp.service.RazorpayGateway;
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
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Triad unit tests for {@link PaymentServicesImpl} covering idempotency, COD confirmation, OTP verification, and stock deduction.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PaymentServicesImpl Unit Tests")
class PaymentServicesImplUnitTest {

    @Mock
    private PaymentTransactionRepository paymentRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private InvoiceIssuanceService invoiceIssuanceService;

    @Mock
    private InventoryReservationService inventoryReservationService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private OtpDeliveryService otpDeliveryService;

    @Mock
    private RazorpayGateway razorpayGateway;

    private PaymentServicesImpl paymentService;
    private User customer;
    private Product product;
    private Order order;

    /**
     * Initializes the payment service, authenticated customer, and sample order before each test.
     */
    @BeforeEach
    void setUp() {
        paymentService = new PaymentServicesImpl(
                paymentRepository,
                orderRepository,
                productRepository,
                cartItemRepository,
                userRepository,
                invoiceIssuanceService,
                inventoryReservationService,
                true,
                passwordEncoder,
                otpDeliveryService,
                razorpayGateway,
                false,
                "");

        customer = User.builder().id(1L).fullName("Karan").email("karan@example.com").role(Role.CUSTOMER).enabled(true).build();
        lenient().when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(customer));
        product = Product.builder().id(10L).title("Mouse").stockQuantity(10).build();
        OrderItem item = OrderItem.builder().id(1L).product(product).quantity(2).build();
        order = Order.builder()
                .id(100L)
                .orderNumber("AMZ-2026-100")
                .user(customer)
                .status(OrderStatus.PAYMENT_PENDING)
                .grandTotal(new BigDecimal("1180.00"))
                .items(List.of(item))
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
     * Verifies idempotency key returns the existing transaction without creating a duplicate.
     */
    @Test
    @DisplayName("should return existing transaction for duplicate idempotency key")
    void shouldReturnExistingTransactionForIdempotencyKey() {
        PaymentTransaction existing = PaymentTransaction.builder()
                .transactionId("TXN-EXISTING")
                .order(order)
                .user(customer)
                .paymentMethod(PaymentMethod.CARD)
                .status(PaymentStatus.OTP_REQUIRED)
                .maskedInstrument("**** **** **** 0000")
                .rawOtpCode("123456")
                .amount(new BigDecimal("1180.00"))
                .currency("INR")
                .build();

        PaymentInitiateForm form = new PaymentInitiateForm();
        form.setOrderId(100L);
        form.setPaymentMethod(PaymentMethod.CARD);
        form.setCardLast4("0000");
        form.setIdempotencyKey("idem-key-1");

        given(paymentRepository.findByIdempotencyKey("idem-key-1")).willReturn(Optional.of(existing));

        ApiResponseDto<PaymentDto> response = paymentService.initiatePayment(form);

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getData().getTransactionId()).isEqualTo("TXN-EXISTING");
        assertThat(response.getData().getDevOtpHint()).isEqualTo("123456");
    }

    /**
     * Verifies COD payment immediately confirms the order, deducts stock, and assigns invoice number.
     */
    @Test
    @DisplayName("should confirm COD order immediately and deduct inventory")
    void shouldConfirmCodPaymentImmediately() {
        PaymentInitiateForm form = new PaymentInitiateForm();
        form.setOrderId(100L);
        form.setPaymentMethod(PaymentMethod.COD);
        form.setIdempotencyKey("idem-cod-1");

        given(paymentRepository.findByIdempotencyKey("idem-cod-1")).willReturn(Optional.empty());
        given(orderRepository.findByIdAndUserIdForUpdate(100L, 1L)).willReturn(Optional.of(order));
        given(paymentRepository.findByOrderIdAndStatusInForUpdate(100L, List.of(
                PaymentStatus.INITIATED, PaymentStatus.OTP_REQUIRED))).willReturn(List.of());
        given(inventoryReservationService.consume(org.mockito.ArgumentMatchers.eq(order), any(LocalDateTime.class)))
                .willReturn(true);
        given(paymentRepository.save(any(PaymentTransaction.class))).willAnswer(inv -> inv.getArgument(0));

        ApiResponseDto<PaymentDto> response = paymentService.initiatePayment(form);

        assertThat(response.getData().getStatus()).isEqualTo(PaymentStatus.COLLECTION_PENDING);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(order.getInvoiceNumber()).isEqualTo("INV-AMZ-2026-100");
        then(inventoryReservationService).should().consume(org.mockito.ArgumentMatchers.eq(order), any(LocalDateTime.class));
        then(orderRepository).should().save(order);
    }

    /**
     * Verifies valid OTP verification transitions payment to SUCCEEDED and order to PAID.
     */
    @Test
    @DisplayName("should verify valid OTP and mark order as PAID")
    void shouldVerifyValidOtpAndMarkOrderPaid() {
        PaymentTransaction tx = PaymentTransaction.builder()
                .transactionId("TXN-123")
                .order(order)
                .user(customer)
                .paymentMethod(PaymentMethod.UPI)
                .status(PaymentStatus.OTP_REQUIRED)
                .otpHash("encoded-654321")
                .otpExpiresAt(LocalDateTime.now().plusMinutes(3))
                .amount(new BigDecimal("1180.00"))
                .currency("INR")
                .build();

        PaymentVerifyForm form = new PaymentVerifyForm();
        form.setTransactionId("TXN-123");
        form.setOtpCode("654321");

        given(paymentRepository.findOrderIdByTransactionId("TXN-123")).willReturn(Optional.of(100L));
        given(paymentRepository.findByTransactionIdForUpdate("TXN-123")).willReturn(Optional.of(tx));
        given(passwordEncoder.matches("654321", "encoded-654321")).willReturn(true);
        given(orderRepository.findByIdAndUserIdForUpdate(100L, 1L)).willReturn(Optional.of(order));
        given(inventoryReservationService.consume(org.mockito.ArgumentMatchers.eq(order), any(LocalDateTime.class)))
                .willReturn(true);
        given(paymentRepository.save(tx)).willReturn(tx);
        given(paymentRepository.findByOrderIdAndStatusInForUpdate(100L, List.of(
                PaymentStatus.INITIATED, PaymentStatus.OTP_REQUIRED))).willReturn(List.of());

        ApiResponseDto<PaymentDto> response = paymentService.verifyPayment(form);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        then(inventoryReservationService).should().consume(org.mockito.ArgumentMatchers.eq(order), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("should deliver the online payment OTP to the account email")
    void shouldDeliverOnlinePaymentOtp() {
        PaymentInitiateForm form = new PaymentInitiateForm();
        form.setOrderId(100L);
        form.setPaymentMethod(PaymentMethod.CARD);
        form.setCardLast4("4242");
        form.setCardNetwork("VISA");
        form.setIdempotencyKey("idem-card-delivery");

        given(paymentRepository.findByIdempotencyKey("idem-card-delivery")).willReturn(Optional.empty());
        given(orderRepository.findByIdAndUserIdForUpdate(100L, 1L)).willReturn(Optional.of(order));
        given(paymentRepository.findByOrderIdAndStatusInForUpdate(100L, List.of(
                PaymentStatus.INITIATED, PaymentStatus.OTP_REQUIRED))).willReturn(List.of());
        given(passwordEncoder.encode(any(String.class))).willReturn("encoded-otp");
        given(paymentRepository.save(any(PaymentTransaction.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        ApiResponseDto<PaymentDto> response = paymentService.initiatePayment(form);

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getData().getDevOtpHint()).matches("\\d{6}");
        org.mockito.ArgumentCaptor<OtpDeliveryRequest> delivery = org.mockito.ArgumentCaptor.forClass(OtpDeliveryRequest.class);
        then(otpDeliveryService).should().send(delivery.capture());
        assertThat(delivery.getValue().recipient()).isEqualTo(customer.getEmail());
        assertThat(delivery.getValue().purpose()).isEqualTo("payment verification");
        assertThat(delivery.getValue().code()).matches("\\d{6}");
        assertThat(delivery.getValue().referenceType()).isEqualTo(OtpDeliveryReferenceType.PAYMENT_TRANSACTION);
        assertThat(delivery.getValue().referenceId()).isEqualTo(response.getData().getTransactionId());
        assertThat(delivery.getValue().expectedCodeHash()).isEqualTo("encoded-otp");
    }

    /**
     * Verifies simulated FAILED outcome records failure reason without deducting stock.
     */
    @Test
    @DisplayName("should record FAILED status when simulateOutcome is FAILED")
    void shouldRecordFailedOutcomeWithoutDeductingStock() {
        PaymentTransaction tx = PaymentTransaction.builder()
                .transactionId("TXN-FAIL")
                .order(order)
                .user(customer)
                .paymentMethod(PaymentMethod.CARD)
                .status(PaymentStatus.OTP_REQUIRED)
                .otpHash("encoded-654321")
                .otpExpiresAt(LocalDateTime.now().plusMinutes(3))
                .build();

        PaymentVerifyForm form = new PaymentVerifyForm();
        form.setTransactionId("TXN-FAIL");
        form.setSimulateOutcome("FAILED");

        given(paymentRepository.findOrderIdByTransactionId("TXN-FAIL")).willReturn(Optional.of(100L));
        given(orderRepository.findByIdAndUserIdForUpdate(100L, 1L)).willReturn(Optional.of(order));
        given(paymentRepository.findByTransactionIdForUpdate("TXN-FAIL")).willReturn(Optional.of(tx));
        given(paymentRepository.save(tx)).willReturn(tx);

        ApiResponseDto<PaymentDto> response = paymentService.verifyPayment(form);

        assertThat(response.getData().getStatus()).isEqualTo(PaymentStatus.FAILED);
        assertThat(product.getStockQuantity()).isEqualTo(10);
    }

    /**
     * Verifies wrong OTP code throws BadRequestException.
     */
    @Test
    @DisplayName("should throw BadRequestException when OTP code is invalid")
    void shouldReturnBadRequestOnInvalidOtpAndPersistAttempt() {
        PaymentTransaction tx = PaymentTransaction.builder()
                .transactionId("TXN-123")
                .order(order)
                .user(customer)
                .status(PaymentStatus.OTP_REQUIRED)
                .otpHash("encoded-654321")
                .otpExpiresAt(LocalDateTime.now().plusMinutes(3))
                .build();

        PaymentVerifyForm form = new PaymentVerifyForm();
        form.setTransactionId("TXN-123");
        form.setOtpCode("000000");

        given(paymentRepository.findOrderIdByTransactionId("TXN-123")).willReturn(Optional.of(100L));
        given(orderRepository.findByIdAndUserIdForUpdate(100L, 1L)).willReturn(Optional.of(order));
        given(paymentRepository.findByTransactionIdForUpdate("TXN-123")).willReturn(Optional.of(tx));
        given(passwordEncoder.matches("000000", "encoded-654321")).willReturn(false);

        ApiResponseDto<PaymentDto> response = paymentService.verifyPayment(form);

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getMessage()).contains("Invalid payment OTP");
        assertThat(tx.getAttemptCount()).isEqualTo(1);
        then(paymentRepository).should().save(tx);
    }

    /**
     * Verifies accessing another user's payment transaction throws ForbiddenException.
     */
    @Test
    @DisplayName("should throw ForbiddenException when non-owner accesses payment status")
    void shouldThrowForbiddenWhenNonOwnerAccessesPayment() {
        User other = User.builder().id(99L).role(Role.CUSTOMER).build();
        PaymentTransaction tx = PaymentTransaction.builder().transactionId("TXN-OTHER").user(other).order(order).build();

        given(paymentRepository.findByTransactionId("TXN-OTHER")).willReturn(Optional.of(tx));

        assertThatThrownBy(() -> paymentService.getPaymentStatus("TXN-OTHER"))
                .isInstanceOf(ForbiddenException.class);
    }

    /**
     * Verifies initiating payment on an already DELIVERED order throws BusinessConflictException.
     */
    @Test
    @DisplayName("should throw BusinessConflictException when order is not eligible for payment")
    void shouldThrowConflictWhenOrderNotEligibleForPayment() {
        order.setStatus(OrderStatus.DELIVERED);
        PaymentInitiateForm form = new PaymentInitiateForm();
        form.setOrderId(100L);
        form.setPaymentMethod(PaymentMethod.UPI);
        form.setUpiId("buyer@bank");
        form.setIdempotencyKey("idem-ineligible");

        given(paymentRepository.findByIdempotencyKey("idem-ineligible")).willReturn(Optional.empty());
        given(orderRepository.findByIdAndUserIdForUpdate(100L, 1L)).willReturn(Optional.of(order));

        assertThatThrownBy(() -> paymentService.initiatePayment(form))
                .isInstanceOf(BusinessConflictException.class);
    }
}
