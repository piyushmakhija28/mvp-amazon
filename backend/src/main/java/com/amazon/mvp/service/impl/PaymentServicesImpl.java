package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.PaymentDto;
import com.amazon.mvp.dto.PaymentConfigurationDto;
import com.amazon.mvp.dto.RazorpayCheckoutDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.PaymentTransaction;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.PaymentMethod;
import com.amazon.mvp.enums.PaymentStatus;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.enums.OtpDeliveryReferenceType;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.form.PaymentVerifyForm;
import com.amazon.mvp.form.RazorpayPaymentVerifyForm;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.CartItemRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.PaymentServices;
import com.amazon.mvp.service.RazorpayGateway;
import com.amazon.mvp.service.OtpDeliveryService;
import com.amazon.mvp.service.OtpDeliveryRequest;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service implementation for the simulated payment gateway with idempotency, delivered OTP challenges, and reservation settlement.
 */
@Service
class PaymentServicesImpl extends PaymentServiceHelper implements PaymentServices {

    private static final BigDecimal COD_MAX_ORDER_TOTAL = new BigDecimal("50000.00");

    private static final int MAX_OTP_ATTEMPTS = 3;
    private final InventoryReservationService inventoryReservationService;
    private final RazorpayGateway razorpayGateway;
    private final boolean razorpayEnabled;
    private final String razorpayKeyId;

    PaymentServicesImpl(
            PaymentTransactionRepository paymentRepository,
            OrderRepository orderRepository,
            ProductRepository productRepository,
            CartItemRepository cartItemRepository,
            UserRepository userRepository,
            InvoiceIssuanceService invoiceIssuanceService,
            InventoryReservationService inventoryReservationService,
            @Value("${app.auth.expose-dev-otp:false}") boolean exposeDevOtp,
            PasswordEncoder passwordEncoder,
            OtpDeliveryService otpDeliveryService,
            RazorpayGateway razorpayGateway,
            @Value("${app.payment.razorpay.enabled:false}") boolean razorpayEnabled,
            @Value("${app.payment.razorpay.key-id:}") String razorpayKeyId) {
        super(paymentRepository, orderRepository, productRepository, cartItemRepository, userRepository,
                invoiceIssuanceService, exposeDevOtp, passwordEncoder, otpDeliveryService);
        this.inventoryReservationService = inventoryReservationService;
        this.razorpayGateway = razorpayGateway;
        this.razorpayEnabled = razorpayEnabled;
        this.razorpayKeyId = razorpayKeyId;
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<PaymentConfigurationDto> getConfiguration() {
        return ApiResponseDto.ok(new PaymentConfigurationDto(razorpayEnabled),
                ServiceMessageConstants.PAYMENT_CONFIGURATION_FETCHED, 200);
    }

    @Override
    @Transactional
    public ApiResponseDto<PaymentDto> initiatePayment(PaymentInitiateForm form) {
        if (!razorpayEnabled && !form.hasValidSimulatorInstrumentDetails()) {
            throw new BadRequestException("Complete the payment method details before continuing");
        }
        User currentUser = SecurityUtils.getCurrentUser();
        Optional<PaymentTransaction> existing = paymentRepository.findByIdempotencyKey(form.getIdempotencyKey().trim());
        if (existing.isPresent()) {
            PaymentTransaction tx = existing.get();
            ensureIdempotencyPayloadMatches(tx, form, currentUser);
            return ApiResponseDto.ok(toPaymentResponse(tx), ServiceMessageConstants.PAYMENT_INITIATED, 201);
        }

        Order order = lockOrderForUser(form.getOrderId(), currentUser);
        // A concurrent request using the same key may have committed while this request waited for the order lock.
        existing = paymentRepository.findByIdempotencyKey(form.getIdempotencyKey().trim());
        if (existing.isPresent()) {
            PaymentTransaction tx = existing.get();
            ensureIdempotencyPayloadMatches(tx, form, currentUser);
            return ApiResponseDto.ok(toPaymentResponse(tx), ServiceMessageConstants.PAYMENT_INITIATED, 201);
        }
        if (order.getStatus() != OrderStatus.PAYMENT_PENDING && order.getStatus() != OrderStatus.PLACED) {
            throw new BusinessConflictException("Order is not eligible for payment in status: " + order.getStatus());
        }
        if (form.getPaymentMethod() == PaymentMethod.COD
                && order.getGrandTotal().compareTo(COD_MAX_ORDER_TOTAL) > 0) {
            throw new BadRequestException("Cash on Delivery is unavailable above INR 50,000 (COD_LIMIT_EXCEEDED)");
        }

        List<PaymentTransaction> pendingTransactions = paymentRepository.findByOrderIdAndStatusInForUpdate(
                order.getId(), List.of(PaymentStatus.INITIATED, PaymentStatus.OTP_REQUIRED));
        LocalDateTime now = LocalDateTime.now();
        for (PaymentTransaction pending : pendingTransactions) {
            boolean expired = pending.getStatus() == PaymentStatus.OTP_REQUIRED
                    && (pending.getOtpExpiresAt() == null || now.isAfter(pending.getOtpExpiresAt()));
            if (!expired) {
                throw new BusinessConflictException("An active payment challenge already exists for this order");
            }
            pending.setStatus(PaymentStatus.FAILED);
            pending.setFailureReason("Payment OTP expired before a replacement was initiated");
            pending.setProcessedAt(now);
            paymentRepository.save(pending);
        }

        String maskedInstrument = maskInstrument(form);
        String transactionId = "TXN-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        inventoryReservationService.ensureReservation(
                order, now.plusMinutes(OTP_EXPIRY_MINUTES), now);

        PaymentTransaction.PaymentTransactionBuilder builder = PaymentTransaction.builder()
                .transactionId(transactionId)
                .order(order)
                .user(currentUser)
                .paymentMethod(form.getPaymentMethod())
                .amount(order.getGrandTotal())
                .currency("INR")
                .idempotencyKey(form.getIdempotencyKey().trim())
                .maskedInstrument(maskedInstrument);

        if (form.getPaymentMethod() == PaymentMethod.COD) {
            if (!inventoryReservationService.consume(order, now)) {
                throw new BusinessConflictException("Inventory reservation expired before COD confirmation");
            }
            order.transitionTo(OrderStatus.CONFIRMED, "Cash on Delivery order confirmed");
            assignInvoiceNumberIfAbsent(order);
            orderRepository.save(order);
            invoiceIssuanceService.issueFor(order);
            clearCartAfterSettlement(order);

            failPendingSiblingPayments(order.getId(), null);

            PaymentTransaction saved = paymentRepository.save(builder
                    .status(PaymentStatus.COLLECTION_PENDING)
                    .processedAt(LocalDateTime.now())
                    .build());
            return ApiResponseDto.ok(toPaymentDto(saved), ServiceMessageConstants.PAYMENT_INITIATED, 201);
        }

        String demoOtp = razorpayEnabled ? null : String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        PaymentTransaction.PaymentTransactionBuilder onlineBuilder = builder
                .status(razorpayEnabled ? PaymentStatus.INITIATED : PaymentStatus.OTP_REQUIRED)
                .otpExpiresAt(now.plusMinutes(OTP_EXPIRY_MINUTES));
        if (!razorpayEnabled) {
            onlineBuilder.otpHash(passwordEncoder.encode(demoOtp)).rawOtpCode(demoOtp);
        }
        PaymentTransaction transaction = onlineBuilder.build();
        PaymentTransaction saved = paymentRepository.save(transaction);
        if (razorpayEnabled) {
            long amountMinor = order.getGrandTotal().movePointRight(2).longValueExact();
            String providerOrderId = razorpayGateway.createOrder(
                    saved.getTransactionId(), amountMinor, saved.getCurrency(),
                    Map.of("localOrderId", order.getId().toString(), "transactionId", saved.getTransactionId()));
            saved.setProviderOrderId(providerOrderId);
            saved = paymentRepository.saveAndFlush(saved);
            return ApiResponseDto.ok(toPaymentResponse(saved), ServiceMessageConstants.PAYMENT_INITIATED, 201);
        }
        saved.setRawOtpCode(demoOtp);
        otpDeliveryService.send(new OtpDeliveryRequest(
                currentUser.getEmail(),
                "payment verification",
                demoOtp,
                OTP_EXPIRY_MINUTES * 60L,
                OtpDeliveryReferenceType.PAYMENT_TRANSACTION,
                saved.getTransactionId(),
                saved.getOtpHash()));
        return ApiResponseDto.ok(toPaymentResponse(saved), ServiceMessageConstants.PAYMENT_INITIATED, 201);
    }

    @Override
    @Transactional
    public ApiResponseDto<PaymentDto> verifyPayment(PaymentVerifyForm form) {
        if (razorpayEnabled) {
            throw new BadRequestException("Use Razorpay Checkout to complete this payment");
        }
        User currentUser = SecurityUtils.getCurrentUser();
        Long orderId = paymentRepository.findOrderIdByTransactionId(form.getTransactionId().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found: " + form.getTransactionId()));
        // All payment and cancellation paths take locks in order -> payment order to avoid deadlocks.
        Order order = lockOrderForUser(orderId, currentUser);
        PaymentTransaction tx = paymentRepository.findByTransactionIdForUpdate(form.getTransactionId().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found: " + form.getTransactionId()));
        verifyOwnership(tx, currentUser);

        if (tx.getStatus().isTerminal()) {
            throw new BusinessConflictException("Payment transaction is already finalized with status: " + tx.getStatus());
        }
        if (tx.getAttemptCount() >= MAX_OTP_ATTEMPTS) {
            LocalDateTime now = LocalDateTime.now();
            tx.setStatus(PaymentStatus.FAILED);
            tx.setFailureReason("Payment OTP challenge locked after too many failed attempts");
            tx.setProcessedAt(now);
            inventoryReservationService.releaseOrRestock(order, now);
            paymentRepository.save(tx);
            return ApiResponseDto.error("Payment OTP challenge is locked after too many failed attempts", 401);
        }

        String outcome = form.getSimulateOutcome() != null ? form.getSimulateOutcome().trim().toUpperCase() : "SUCCESS";
        if ("FAILED".equals(outcome)) {
            tx.setStatus(PaymentStatus.FAILED);
            tx.setFailureReason("Payment declined by simulated gateway");
            tx.setProcessedAt(LocalDateTime.now());
            inventoryReservationService.releaseOrRestock(order, LocalDateTime.now());
            PaymentTransaction saved = paymentRepository.save(tx);
            return ApiResponseDto.ok(toPaymentDto(saved), ServiceMessageConstants.PAYMENT_PROCESSED, 200);
        }

        if (form.getOtpCode() == null || form.getOtpCode().isBlank()) {
            throw new BadRequestException("OTP code is required to verify payment");
        }
        LocalDateTime verificationTime = LocalDateTime.now();
        if (tx.getOtpExpiresAt() == null || !tx.getOtpExpiresAt().isAfter(verificationTime)) {
            LocalDateTime now = verificationTime;
            tx.setStatus(PaymentStatus.FAILED);
            tx.setFailureReason("Payment OTP expired before settlement");
            tx.setProcessedAt(now);
            inventoryReservationService.releaseOrRestock(order, now);
            paymentRepository.save(tx);
            return ApiResponseDto.error("Payment OTP has expired; please initiate a new payment", 400);
        }
        if (!passwordEncoder.matches(form.getOtpCode().trim(), tx.getOtpHash())) {
            tx.setAttemptCount(tx.getAttemptCount() + 1);
            if (tx.getAttemptCount() >= MAX_OTP_ATTEMPTS) {
                tx.setStatus(PaymentStatus.FAILED);
                tx.setFailureReason("Payment OTP challenge locked after too many failed attempts");
                tx.setProcessedAt(LocalDateTime.now());
                inventoryReservationService.releaseOrRestock(order, LocalDateTime.now());
            }
            paymentRepository.save(tx);
            String message = tx.getAttemptCount() >= MAX_OTP_ATTEMPTS
                    ? "Payment OTP challenge is locked after too many failed attempts"
                    : "Invalid payment OTP code";
            return ApiResponseDto.error(message, tx.getAttemptCount() >= MAX_OTP_ATTEMPTS ? 401 : 400);
        }

        if (order.getStatus() != OrderStatus.PAYMENT_PENDING && order.getStatus() != OrderStatus.PLACED) {
            throw new BusinessConflictException("Order is not eligible for payment in status: " + order.getStatus());
        }
        LocalDateTime settlementTime = LocalDateTime.now();
        if (!inventoryReservationService.consume(order, settlementTime)) {
            tx.setStatus(PaymentStatus.FAILED);
            tx.setFailureReason("Inventory reservation expired before payment settlement");
            tx.setProcessedAt(settlementTime);
            paymentRepository.save(tx);
            return ApiResponseDto.error("Inventory reservation expired; initiate checkout again", 409);
        }
        order.transitionTo(OrderStatus.PAID, "Payment verified via " + tx.getPaymentMethod().name());
        assignInvoiceNumberIfAbsent(order);
        orderRepository.save(order);
        invoiceIssuanceService.issueFor(order);
        clearCartAfterSettlement(order);

        failPendingSiblingPayments(order.getId(), tx.getId());

        tx.setStatus(PaymentStatus.SUCCEEDED);
        tx.setProcessedAt(LocalDateTime.now());
        PaymentTransaction saved = paymentRepository.save(tx);
        return ApiResponseDto.ok(toPaymentDto(saved), ServiceMessageConstants.PAYMENT_PROCESSED, 200);
    }

    @Override
    @Transactional
    public ApiResponseDto<PaymentDto> verifyRazorpayPayment(RazorpayPaymentVerifyForm form) {
        if (!razorpayEnabled) {
            throw new BadRequestException("Razorpay payment mode is disabled");
        }
        User currentUser = SecurityUtils.getCurrentUser();
        Long orderId = paymentRepository.findOrderIdByProviderOrderId(form.getRazorpayOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Razorpay order not found"));
        Order order = lockOrderForUser(orderId, currentUser);
        PaymentTransaction tx = paymentRepository.findByProviderOrderIdForUpdate(form.getRazorpayOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Razorpay order not found"));
        verifyOwnership(tx, currentUser);

        if (tx.getStatus() == PaymentStatus.SUCCEEDED
                && form.getRazorpayPaymentId().equals(tx.getProviderPaymentId())) {
            return ApiResponseDto.ok(toPaymentDto(tx), ServiceMessageConstants.PAYMENT_PROCESSED, 200);
        }
        if (tx.getStatus() != PaymentStatus.INITIATED || tx.getProviderOrderId() == null) {
            throw new BusinessConflictException("Payment is no longer awaiting Razorpay confirmation");
        }
        if (!tx.getProviderOrderId().equals(form.getRazorpayOrderId())
                || !razorpayGateway.verifyCheckoutSignature(
                        tx.getProviderOrderId(), form.getRazorpayPaymentId(), form.getRazorpaySignature())) {
            throw new com.amazon.mvp.exception.UnauthorizedException("Razorpay payment signature is invalid");
        }

        RazorpayGateway.ProviderPayment providerPayment = razorpayGateway.fetchPayment(form.getRazorpayPaymentId());
        if (!providerPayment.id().equals(form.getRazorpayPaymentId())
                || !providerPayment.orderId().equals(tx.getProviderOrderId())
                || providerPayment.amountMinor() != tx.getAmount().movePointRight(2).longValueExact()
                || !providerPayment.currency().equals(tx.getCurrency())) {
            if (providerPayment.captured()) {
                markProviderPaymentForReconciliation(tx, providerPayment,
                        "Razorpay captured funds whose payment details do not match this order");
                return ApiResponseDto.error(
                        "Payment was captured but needs reconciliation; contact support with transaction "
                                + tx.getTransactionId(), 409);
            }
            throw new com.amazon.mvp.exception.BusinessConflictException(
                    "Razorpay payment does not match this order's amount and currency");
        }
        if ("authorized".equalsIgnoreCase(providerPayment.status()) && !providerPayment.captured()) {
            providerPayment = razorpayGateway.capturePayment(
                    providerPayment.id(), providerPayment.amountMinor(), providerPayment.currency());
        }
        if (!providerPayment.captured() || !"captured".equalsIgnoreCase(providerPayment.status())) {
            throw new com.amazon.mvp.exception.BusinessConflictException(
                    "Razorpay has not confirmed a captured payment");
        }
        if (!providerPayment.id().equals(form.getRazorpayPaymentId())
                || !providerPayment.orderId().equals(tx.getProviderOrderId())
                || providerPayment.amountMinor() != tx.getAmount().movePointRight(2).longValueExact()
                || !providerPayment.currency().equals(tx.getCurrency())) {
            markProviderPaymentForReconciliation(tx, providerPayment,
                    "Razorpay capture response did not match the local payment");
            return ApiResponseDto.error(
                    "Payment was captured but needs reconciliation; contact support with transaction "
                            + tx.getTransactionId(), 409);
        }

        return settleCapturedProviderPayment(order, tx, providerPayment);
    }

    @Override
    @Transactional
    public void applyRazorpayWebhook(String eventType, RazorpayGateway.ProviderPayment providerPayment) {
        if (!razorpayEnabled) {
            throw new BadRequestException("Razorpay payment mode is disabled");
        }
        Long orderId = paymentRepository.findOrderIdByProviderOrderId(providerPayment.orderId()).orElse(null);
        if (orderId == null) {
            return; // Signed events for unknown, stale provider orders are acknowledged and retained in the inbox.
        }
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found for Razorpay event"));
        PaymentTransaction tx = paymentRepository.findByProviderOrderIdForUpdate(providerPayment.orderId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for Razorpay event"));

        if ("payment.failed".equals(eventType)) {
            if (tx.getStatus() == PaymentStatus.INITIATED && !providerPayment.captured()) {
                tx.setStatus(PaymentStatus.FAILED);
                tx.setFailureReason("Payment declined by Razorpay");
                tx.setProcessedAt(LocalDateTime.now());
                inventoryReservationService.releaseOrRestock(order, LocalDateTime.now());
                paymentRepository.save(tx);
            }
            return;
        }
        if (!"payment.captured".equals(eventType)) {
            return;
        }
        if (!providerPayment.captured() || !"captured".equalsIgnoreCase(providerPayment.status())) {
            return;
        }
        if (tx.getStatus() == PaymentStatus.SUCCEEDED
                && providerPayment.id().equals(tx.getProviderPaymentId())) {
            return;
        }
        if (providerPayment.amountMinor() != tx.getAmount().movePointRight(2).longValueExact()
                || !providerPayment.currency().equals(tx.getCurrency())) {
            markProviderPaymentForReconciliation(tx, providerPayment,
                    "Razorpay captured amount or currency does not match the local payment");
            return;
        }
        if (tx.getStatus() != PaymentStatus.INITIATED) {
            markProviderPaymentForReconciliation(tx, providerPayment,
                    "Razorpay captured funds after the local payment attempt was finalized");
            return;
        }
        settleCapturedProviderPayment(order, tx, providerPayment);
    }

    @Override
    @Transactional
    public void applyRazorpayRefundWebhook(String eventType, RazorpayGateway.ProviderRefund providerRefund) {
        if (!razorpayEnabled) {
            throw new BadRequestException("Razorpay payment mode is disabled");
        }
        Long orderId = paymentRepository.findOrderIdByProviderRefundId(providerRefund.id()).orElse(null);
        if (orderId == null) {
            return;
        }
        orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found for Razorpay refund event"));
        PaymentTransaction tx = paymentRepository.findByProviderRefundIdForUpdate(providerRefund.id())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for Razorpay refund event"));
        long expectedAmount = tx.getAmount().movePointRight(2).longValueExact();
        if (!providerRefund.paymentId().equals(tx.getProviderPaymentId())
                || providerRefund.amountMinor() != expectedAmount
                || !providerRefund.currency().equals(tx.getCurrency())) {
            markProviderPaymentForReconciliation(tx,
                    "Razorpay refund event did not match the captured payment");
            return;
        }
        if ("refund.processed".equals(eventType) && "processed".equalsIgnoreCase(providerRefund.status())
                && tx.getStatus() != PaymentStatus.REFUNDED) {
            tx.setStatus(PaymentStatus.REFUNDED);
            tx.setFailureReason(null);
            tx.setProcessedAt(LocalDateTime.now());
            paymentRepository.save(tx);
        } else if (tx.getStatus() == PaymentStatus.REFUND_INITIATED
                && ("refund.failed".equals(eventType) || "failed".equalsIgnoreCase(providerRefund.status()))) {
            tx.setStatus(PaymentStatus.RECONCILIATION);
            tx.setFailureReason("Razorpay refund failed; manual refund action is required");
            tx.setProcessedAt(LocalDateTime.now());
            paymentRepository.save(tx);
        }
    }

    private ApiResponseDto<PaymentDto> settleCapturedProviderPayment(
            Order order, PaymentTransaction tx, RazorpayGateway.ProviderPayment providerPayment) {
        LocalDateTime settlementTime = LocalDateTime.now();
        if (!inventoryReservationService.consume(order, settlementTime)) {
            markProviderPaymentForReconciliation(tx, providerPayment,
                    "Razorpay captured funds, but the inventory reservation was unavailable; refund review required");
            return ApiResponseDto.error(
                    "Payment was captured but needs reconciliation; contact support with transaction "
                            + tx.getTransactionId(), 409);
        }
        order.transitionTo(OrderStatus.PAID, "Payment captured via Razorpay");
        assignInvoiceNumberIfAbsent(order);
        orderRepository.save(order);
        invoiceIssuanceService.issueFor(order);
        clearCartAfterSettlement(order);
        failPendingSiblingPayments(order.getId(), tx.getId());
        tx.setProviderPaymentId(providerPayment.id());
        tx.setStatus(PaymentStatus.SUCCEEDED);
        tx.setProcessedAt(settlementTime);
        PaymentTransaction saved = paymentRepository.save(tx);
        return ApiResponseDto.ok(toPaymentDto(saved), ServiceMessageConstants.PAYMENT_PROCESSED, 200);
    }

    private void markProviderPaymentForReconciliation(
            PaymentTransaction tx, RazorpayGateway.ProviderPayment providerPayment, String reason) {
        tx.setProviderPaymentId(providerPayment.id());
        tx.setStatus(PaymentStatus.RECONCILIATION);
        tx.setFailureReason(reason);
        tx.setProcessedAt(LocalDateTime.now());
        paymentRepository.save(tx);
    }

    private void markProviderPaymentForReconciliation(
            PaymentTransaction tx, String reason) {
        tx.setStatus(PaymentStatus.RECONCILIATION);
        tx.setFailureReason(reason);
        tx.setProcessedAt(LocalDateTime.now());
        paymentRepository.save(tx);
    }

    private Order lockOrderForUser(Long orderId, User user) {
        if (orderId == null || orderId <= 0) {
            throw new BadRequestException("Order ID must be positive");
        }
        if (user.getRole() == Role.ADMIN) {
            return orderRepository.findByIdForUpdate(orderId)
                    .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        }
        return orderRepository.findByIdAndUserIdForUpdate(orderId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
    }

    private void ensureIdempotencyPayloadMatches(PaymentTransaction tx, PaymentInitiateForm form, User user) {
        verifyOwnership(tx, user);
        if (!tx.getOrder().getId().equals(form.getOrderId())
                || tx.getPaymentMethod() != form.getPaymentMethod()
                || !java.util.Objects.equals(tx.getMaskedInstrument(), maskInstrument(form))) {
            throw new BusinessConflictException("Idempotency key was already used with different payment details");
        }
    }

    private void failPendingSiblingPayments(Long orderId, Long settledTransactionId) {
        for (PaymentTransaction sibling : paymentRepository.findByOrderIdAndStatusInForUpdate(
                orderId, List.of(PaymentStatus.INITIATED, PaymentStatus.OTP_REQUIRED))) {
            if (settledTransactionId != null && settledTransactionId.equals(sibling.getId())) {
                continue;
            }
            sibling.setStatus(PaymentStatus.FAILED);
            sibling.setFailureReason("Another payment settled this order");
            sibling.setProcessedAt(LocalDateTime.now());
            paymentRepository.save(sibling);
        }
    }

    @Override
    public ApiResponseDto<PaymentDto> getPaymentStatus(String transactionId) {
        User currentUser = SecurityUtils.getCurrentUser();
        PaymentTransaction tx = paymentRepository.findByTransactionId(transactionId.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Payment transaction not found: " + transactionId));
        verifyOwnership(tx, currentUser);
        return ApiResponseDto.ok(toPaymentResponse(tx), ServiceMessageConstants.PAYMENT_FETCHED, 200);
    }

    private PaymentDto toPaymentResponse(PaymentTransaction tx) {
        if (!razorpayEnabled || tx.getProviderOrderId() == null || tx.getStatus().isTerminal()) {
            return toPaymentDto(tx);
        }
        return toPaymentDto(tx, RazorpayCheckoutDto.builder()
                .keyId(razorpayKeyId)
                .orderId(tx.getProviderOrderId())
                .amount(tx.getAmount().movePointRight(2).longValueExact())
                .currency(tx.getCurrency())
                .merchantName("Amazon MVP")
                .description("Order " + tx.getOrder().getOrderNumber())
                .prefillName(tx.getUser().getFullName())
                .prefillEmail(tx.getUser().getEmail())
                .prefillContact(tx.getOrder().getShippingPhone())
                .build());
    }
}
