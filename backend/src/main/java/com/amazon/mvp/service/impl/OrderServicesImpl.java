package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.OrderDto;
import com.amazon.mvp.dto.OrderItemDto;
import com.amazon.mvp.dto.OrderSummaryDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.Address;
import com.amazon.mvp.entity.OrderItem;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.dto.OrderDto;
import com.amazon.mvp.dto.OrderQuoteDto;
import com.amazon.mvp.dto.OrderSummaryDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.entity.Coupon;
import com.amazon.mvp.entity.CouponRedemption;
import com.amazon.mvp.enums.DiscountType;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.OrderQuoteForm;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import com.amazon.mvp.repository.CouponRedemptionRepository;
import com.amazon.mvp.repository.CouponRepository;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.OrderTimelineRepository;
import com.amazon.mvp.repository.AddressRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.repository.OrderPaymentSummaryView;
import com.amazon.mvp.repository.OrderItemQuantityView;
import com.amazon.mvp.repository.OrderSummaryPrimaryItemView;
import com.amazon.mvp.entity.PaymentTransaction;
import com.amazon.mvp.enums.PaymentStatus;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.OrderNotificationService;
import com.amazon.mvp.service.OrderServices;
import org.springframework.dao.DataAccessException;
import org.springframework.beans.factory.annotation.Value;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

/**
 * Service implementation handling customer order creation, retrieval, cancellation, and administrative status transitions.
 */
@Service
class OrderServicesImpl extends OrderServiceHelper implements OrderServices {

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final AddressRepository addressRepository;
    private final IndianGstCalculator gstCalculator;
    private final int requiredHsnDigits;
    private final int reservationDurationMinutes;
    private final InventoryReservationService inventoryReservationService;
    private final OrderNotificationService orderNotificationService;
    private final CouponRepository couponRepository;
    private final CouponRedemptionRepository couponRedemptionRepository;
    private final boolean razorpayEnabled;

    OrderServicesImpl(OrderRepository orderRepository, ProductRepository productRepository,
            PaymentTransactionRepository paymentTransactionRepository, AddressRepository addressRepository,
            OrderTimelineRepository orderTimelineRepository,
            IndianGstCalculator gstCalculator,
            InventoryReservationService inventoryReservationService,
            OrderNotificationService orderNotificationService,
            CouponRepository couponRepository,
            CouponRedemptionRepository couponRedemptionRepository,
            @Value("${app.invoice.required-hsn-digits:0}") int requiredHsnDigits,
            @Value("${app.inventory.reservation-duration-minutes:15}") int reservationDurationMinutes,
            @Value("${app.payment.razorpay.enabled:false}") boolean razorpayEnabled) {
        super(orderRepository, productRepository, orderTimelineRepository);
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.addressRepository = addressRepository;
        this.gstCalculator = gstCalculator;
        this.inventoryReservationService = inventoryReservationService;
        this.orderNotificationService = orderNotificationService;
        this.couponRepository = couponRepository;
        this.couponRedemptionRepository = couponRedemptionRepository;
        this.requiredHsnDigits = requiredHsnDigits;
        this.reservationDurationMinutes = reservationDurationMinutes;
        this.razorpayEnabled = razorpayEnabled;
    }

    @Override
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    public ApiResponseDto<OrderDto> createOrder(OrderCreateForm form) {
        User currentUser = SecurityUtils.getCurrentUser();
        Address savedAddress = form.getAddressId() == null ? null
                : addressRepository.findByIdAndUserId(form.getAddressId(), currentUser.getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Saved shipping address not found"));
        Order order = Order.builder()
                .orderNumber(generateOrderNumber())
                .user(currentUser)
                .status(OrderStatus.PAYMENT_PENDING)
                .shippingFullName(savedAddress != null ? savedAddress.getFullName() : form.getShippingFullName().trim())
                .shippingPhone(savedAddress != null ? savedAddress.getPhone() : form.getShippingPhone().trim())
                .shippingLine1(savedAddress != null ? savedAddress.getLine1() : form.getShippingLine1().trim())
                .shippingLine2(savedAddress != null ? savedAddress.getLine2()
                        : form.getShippingLine2() != null ? form.getShippingLine2().trim() : null)
                .shippingCity(savedAddress != null ? savedAddress.getCity() : form.getShippingCity().trim())
                .shippingState(savedAddress != null ? savedAddress.getState() : form.getShippingState().trim())
                .shippingPostalCode(savedAddress != null ? savedAddress.getPostalCode() : form.getShippingPostalCode().trim())
                .shippingCountry(savedAddress != null ? savedAddress.getCountry() : form.getShippingCountry().trim())
                .deliveryNotes(form.getDeliveryNotes() != null ? form.getDeliveryNotes().trim() : null)
                .statusNote("Order created and awaiting payment")
                .build();
        order.transitionTo(OrderStatus.PAYMENT_PENDING, "Order created and awaiting payment");

        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalCgst = BigDecimal.ZERO;
        BigDecimal totalSgst = BigDecimal.ZERO;
        BigDecimal totalIgst = BigDecimal.ZERO;
        for (OrderCreateForm.OrderItemForm itemForm : form.getItems()) {
            Product product = productRepository.findById(itemForm.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + itemForm.getProductId()));
            if (!product.isActive()) {
                throw new BusinessConflictException("Product is no longer active: " + product.getTitle());
            }
            if (!HsnCodeRules.meetsSellerRequirement(product.getHsnCode(), requiredHsnDigits)) {
                throw new BusinessConflictException("Product is missing the HSN code required for tax invoicing: "
                        + product.getTitle());
            }
            if (product.getAvailableStockQuantity() < itemForm.getQuantity()) {
                throw new BusinessConflictException("Insufficient stock for product: " + product.getTitle());
            }

            BigDecimal lineSubtotal = product.getPrice()
                    .multiply(BigDecimal.valueOf(itemForm.getQuantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            IndianGstCalculator.TaxBreakdown lineTax = gstCalculator.calculateLine(
                    lineSubtotal, product.getGstRatePercent(), order.getShippingState(), order.getShippingCountry());
            BigDecimal lineGst = lineTax.totalGstAmount();
            BigDecimal lineCgst = lineTax.cgstAmount();
            BigDecimal lineSgst = lineTax.sgstAmount();
            BigDecimal lineIgst = lineTax.igstAmount();
            BigDecimal lineTotal = lineSubtotal.add(lineGst).setScale(2, RoundingMode.HALF_UP);

            OrderItem orderItem = OrderItem.builder()
                    .product(product)
                    .productTitle(product.getTitle())
                    .sku(product.getSku())
                    .imageUrl(product.getImageUrl())
                    .quantity(itemForm.getQuantity())
                    .unitPrice(product.getPrice())
                    .taxableAmount(lineSubtotal)
                    .gstRatePercent(lineTax.gstRatePercent())
                    .hsnCode(product.getHsnCode())
                    .cgstRatePercent(lineTax.cgstRatePercent())
                    .sgstRatePercent(lineTax.sgstRatePercent())
                    .igstRatePercent(lineTax.igstRatePercent())
                    .gstAmount(lineGst)
                    .cgstAmount(lineCgst)
                    .sgstAmount(lineSgst)
                    .igstAmount(lineIgst)
                    .lineTotal(lineTotal)
                    .build();
            order.addItem(orderItem);
            subtotal = subtotal.add(lineSubtotal);
            totalCgst = totalCgst.add(lineCgst);
            totalSgst = totalSgst.add(lineSgst);
            totalIgst = totalIgst.add(lineIgst);
        }

        BigDecimal cgstAmount = totalCgst.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sgstAmount = totalSgst.setScale(2, RoundingMode.HALF_UP);
        BigDecimal igstAmount = totalIgst.setScale(2, RoundingMode.HALF_UP);
        BigDecimal shippingFee = subtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : STANDARD_SHIPPING_FEE;
        BigDecimal preDiscountGrandTotal = subtotal.add(cgstAmount).add(sgstAmount).add(igstAmount).add(shippingFee)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal roundedSubtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        Coupon appliedCoupon = null;
        BigDecimal discountAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (form.getCouponCode() != null && !form.getCouponCode().isBlank()) {
            String normalizedCode = form.getCouponCode().trim().toUpperCase(Locale.ROOT);
            appliedCoupon = couponRepository.findByCodeIgnoreCaseForUpdate(normalizedCode)
                    .orElseThrow(() -> new BadRequestException("Invalid coupon code: " + normalizedCode));
            discountAmount = computeCouponDiscount(appliedCoupon, roundedSubtotal, LocalDateTime.now());
            appliedCoupon.setUsedCount(appliedCoupon.getUsedCount() + 1);
            couponRepository.save(appliedCoupon);
        }
        BigDecimal grandTotal = preDiscountGrandTotal.subtract(discountAmount).max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        order.setSubtotal(roundedSubtotal);
        order.setCgstAmount(cgstAmount);
        order.setSgstAmount(sgstAmount);
        order.setIgstAmount(igstAmount);
        order.setShippingFee(shippingFee);
        order.setCouponCode(appliedCoupon != null ? appliedCoupon.getCode() : null);
        order.setDiscountAmount(discountAmount);
        order.setGrandTotal(grandTotal);

        Order saved = orderRepository.save(order);
        if (appliedCoupon != null) {
            couponRedemptionRepository.save(CouponRedemption.builder()
                    .coupon(appliedCoupon)
                    .order(saved)
                    .user(currentUser)
                    .discountAmount(discountAmount)
                    .build());
        }
        orderRepository.flush();
        inventoryReservationService.createReservations(
                saved, java.time.LocalDateTime.now().plusMinutes(reservationDurationMinutes));
        orderRepository.flush();
        orderNotificationService.notifyOrderEvent(
                saved,
                "ORDER_PLACED",
                "Order " + saved.getOrderNumber() + " placed",
                "Your order " + saved.getOrderNumber() + " for Rs. " + saved.getGrandTotal() + " has been placed.");
        return ApiResponseDto.ok(toOrderDto(saved), ServiceMessageConstants.ORDER_CREATED, 201);
    }

    @Override
    public ApiResponseDto<OrderQuoteDto> quoteOrder(OrderQuoteForm form) {
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal totalGst = BigDecimal.ZERO;
        for (OrderCreateForm.OrderItemForm itemForm : form.getItems()) {
            Product product = productRepository.findById(itemForm.getProductId())
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + itemForm.getProductId()));
            if (!product.isActive()) {
                throw new BusinessConflictException("Product is unavailable for purchase: " + product.getTitle());
            }
            if (product.getStockQuantity() < itemForm.getQuantity()) {
                throw new BusinessConflictException("Insufficient stock for product: " + product.getTitle());
            }
            BigDecimal lineSubtotal = product.getPrice().multiply(BigDecimal.valueOf(itemForm.getQuantity()));
            BigDecimal lineGst = lineSubtotal.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP);
            subtotal = subtotal.add(lineSubtotal);
            totalGst = totalGst.add(lineGst);
        }

        BigDecimal roundedSubtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal roundedGst = totalGst.setScale(2, RoundingMode.HALF_UP);
        BigDecimal shippingFee = roundedSubtotal.compareTo(FREE_SHIPPING_THRESHOLD) >= 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : STANDARD_SHIPPING_FEE;
        BigDecimal discountAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        String appliedCode = null;
        String couponDescription = null;
        if (form.getCouponCode() != null && !form.getCouponCode().isBlank()) {
            String normalizedCode = form.getCouponCode().trim().toUpperCase(Locale.ROOT);
            Coupon coupon = couponRepository.findByCodeIgnoreCase(normalizedCode)
                    .orElseThrow(() -> new BadRequestException("Invalid coupon code: " + normalizedCode));
            discountAmount = computeCouponDiscount(coupon, roundedSubtotal, LocalDateTime.now());
            appliedCode = coupon.getCode();
            couponDescription = coupon.getDescription();
        }
        BigDecimal grandTotal = roundedSubtotal.add(roundedGst).add(shippingFee)
                .subtract(discountAmount).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        return ApiResponseDto.ok(
                OrderQuoteDto.builder()
                        .subtotal(roundedSubtotal)
                        .gstAmount(roundedGst)
                        .shippingFee(shippingFee)
                        .couponCode(appliedCode)
                        .couponDescription(couponDescription)
                        .discountAmount(discountAmount)
                        .grandTotal(grandTotal)
                        .build(),
                ServiceMessageConstants.ORDER_QUOTE_GENERATED,
                200);
    }

    private BigDecimal computeCouponDiscount(Coupon coupon, BigDecimal subtotal, LocalDateTime now) {
        if (!coupon.isActive()) {
            throw new BadRequestException("Coupon is inactive: " + coupon.getCode());
        }
        if (now.isBefore(coupon.getValidFrom()) || now.isAfter(coupon.getValidUntil())) {
            throw new BadRequestException("Coupon is expired or not yet active: " + coupon.getCode());
        }
        if (coupon.getUsageLimit() != null && coupon.getUsedCount() >= coupon.getUsageLimit()) {
            throw new BusinessConflictException("Coupon usage limit reached: " + coupon.getCode());
        }
        if (subtotal.compareTo(coupon.getMinOrderSubtotal()) < 0) {
            throw new BadRequestException("Minimum order subtotal of Rs. " + coupon.getMinOrderSubtotal()
                    + " required for coupon " + coupon.getCode());
        }
        BigDecimal rawDiscount;
        if (coupon.getDiscountType() == DiscountType.PERCENTAGE) {
            rawDiscount = subtotal.multiply(coupon.getDiscountValue())
                    .divide(new BigDecimal("100.00"), 2, RoundingMode.HALF_UP);
            if (coupon.getMaxDiscountAmount() != null && rawDiscount.compareTo(coupon.getMaxDiscountAmount()) > 0) {
                rawDiscount = coupon.getMaxDiscountAmount();
            }
        } else {
            rawDiscount = coupon.getDiscountValue();
        }
        return rawDiscount.min(subtotal).setScale(2, RoundingMode.HALF_UP);
    }

    private void releaseCouponRedemption(Order order) {
        couponRedemptionRepository.findByOrderId(order.getId()).ifPresent(redemption -> {
            Coupon coupon = couponRepository.findByCodeIgnoreCaseForUpdate(redemption.getCoupon().getCode())
                    .orElse(redemption.getCoupon());
            if (coupon.getUsedCount() > 0) {
                coupon.setUsedCount(coupon.getUsedCount() - 1);
                couponRepository.save(coupon);
            }
            couponRedemptionRepository.delete(redemption);
        });
    }

    @Override
    public ApiResponseDto<PageResponseDto<OrderSummaryDto>> listMyOrders(int page, int size) {
        User currentUser = SecurityUtils.getCurrentUser();
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), MAX_PAGE_SIZE));
        Page<OrderSummaryDto> mapped = toOrderSummaryDtos(
                orderRepository.findByUserIdOrderByCreatedAtDescIdDesc(currentUser.getId(), pageable));
        return ApiResponseDto.ok(PageResponseDto.from(mapped), ServiceMessageConstants.ORDERS_FETCHED, 200);
    }

    @Override
    public ApiResponseDto<OrderDto> getOrderById(Long orderId) {
        User currentUser = SecurityUtils.getCurrentUser();
        Order order = getOrderEntityForUser(orderId, currentUser);
        return ApiResponseDto.ok(toOrderDto(order), ServiceMessageConstants.ORDER_FETCHED, 200);
    }

    @Override
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    public ApiResponseDto<OrderDto> cancelOrder(Long orderId) {
        User currentUser = SecurityUtils.getCurrentUser();
        Order order = getOrderEntityForUserForUpdate(orderId, currentUser);

        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new BusinessConflictException("Order is already cancelled");
        }

        if (!order.getStatus().isCancellableByCustomer()) {
            throw new BusinessConflictException("Cannot cancel an order that has already been shipped or delivered");
        }

        invalidatePendingPayments(order);
        cancelUncollectedCod(order);
        initiateRefunds(order);

        inventoryReservationService.releaseOrRestock(order, java.time.LocalDateTime.now());
        releaseCouponRedemption(order);

        order.transitionTo(OrderStatus.CANCELLED, "Order cancelled by user");
        Order saved = orderRepository.save(order);
        orderNotificationService.notifyOrderEvent(
                saved,
                "ORDER_CANCELLED",
                "Order " + saved.getOrderNumber() + " cancelled",
                "Your order " + saved.getOrderNumber() + " has been cancelled.");
        return ApiResponseDto.ok(toOrderDto(saved), ServiceMessageConstants.ORDER_CANCELLED, 200);
    }

    @Override
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRED)
    public ApiResponseDto<OrderDto> updateOrderStatus(Long orderId, OrderStatusUpdateForm form) {
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));

        if (!order.getStatus().canTransitionTo(form.getStatus())) {
            throw new BusinessConflictException("Invalid order status transition: "
                    + order.getStatus() + " -> " + form.getStatus());
        }
        if (form.getStatus() == OrderStatus.CANCELLED) {
            invalidatePendingPayments(order);
            cancelUncollectedCod(order);
            initiateRefunds(order);
        }
        if (form.getStatus() == OrderStatus.CANCELLED) {
            inventoryReservationService.releaseOrRestock(order, java.time.LocalDateTime.now());
            releaseCouponRedemption(order);
        }

        if (form.getStatus() == OrderStatus.SHIPPED) {
            applyShipmentMetadata(order, form);
        } else if (form.getStatus() == OrderStatus.DELIVERED && order.getDeliveredAt() == null) {
            order.setDeliveredAt(java.time.LocalDateTime.now());
        }

        String note = resolveStatusNote(form, order);
        order.transitionTo(form.getStatus(), note);
        Order saved = orderRepository.save(order);
        dispatchStatusNotification(saved);
        return ApiResponseDto.ok(toOrderDto(saved), ServiceMessageConstants.ORDER_STATUS_UPDATED, 200);
    }

    private void applyShipmentMetadata(Order order, OrderStatusUpdateForm form) {
        if (order.getShippedAt() == null) {
            order.setShippedAt(java.time.LocalDateTime.now());
        }
        if (form.getShippingCarrier() != null && !form.getShippingCarrier().isBlank()) {
            order.setShippingCarrier(form.getShippingCarrier().trim());
        }
        if (form.getTrackingNumber() != null && !form.getTrackingNumber().isBlank()) {
            order.setTrackingNumber(form.getTrackingNumber().trim());
        }
        if (form.getTrackingUrl() != null && !form.getTrackingUrl().isBlank()) {
            order.setTrackingUrl(form.getTrackingUrl().trim());
        }
    }

    private String resolveStatusNote(OrderStatusUpdateForm form, Order order) {
        if (form.getNote() != null && !form.getNote().isBlank()) {
            return form.getNote().trim();
        }
        if (form.getStatus() == OrderStatus.SHIPPED && order.getTrackingNumber() != null) {
            String carrier = order.getShippingCarrier() != null ? order.getShippingCarrier() : "Carrier";
            return "Shipped via " + carrier + " (Tracking: " + order.getTrackingNumber() + ")";
        }
        return "Status updated to " + form.getStatus().name();
    }

    private void dispatchStatusNotification(Order order) {
        switch (order.getStatus()) {
            case CONFIRMED -> orderNotificationService.notifyOrderEvent(
                    order,
                    "ORDER_CONFIRMED",
                    "Order " + order.getOrderNumber() + " confirmed",
                    "Your order " + order.getOrderNumber() + " is confirmed and being prepared for dispatch.");
            case SHIPPED -> {
                String trackingDetail = order.getTrackingNumber() != null
                        ? " via " + (order.getShippingCarrier() != null ? order.getShippingCarrier() : "courier")
                                + " (Tracking: " + order.getTrackingNumber() + ")"
                        : "";
                orderNotificationService.notifyOrderEvent(
                        order,
                        "ORDER_SHIPPED",
                        "Order " + order.getOrderNumber() + " shipped",
                        "Your order " + order.getOrderNumber() + " has shipped" + trackingDetail + ".");
            }
            case DELIVERED -> orderNotificationService.notifyOrderEvent(
                    order,
                    "ORDER_DELIVERED",
                    "Order " + order.getOrderNumber() + " delivered",
                    "Your order " + order.getOrderNumber() + " has been delivered.");
            case CANCELLED -> orderNotificationService.notifyOrderEvent(
                    order,
                    "ORDER_CANCELLED",
                    "Order " + order.getOrderNumber() + " cancelled",
                    "Your order " + order.getOrderNumber() + " has been cancelled.");
            default -> {
            }
        }
    }

    private void invalidatePendingPayments(Order order) {
        for (PaymentTransaction payment : paymentTransactionRepository.findByOrderIdAndStatusInForUpdate(
                order.getId(), java.util.List.of(PaymentStatus.INITIATED, PaymentStatus.OTP_REQUIRED))) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Order cancelled before payment completed");
            payment.setProcessedAt(java.time.LocalDateTime.now());
            paymentTransactionRepository.save(payment);
        }
    }

    /** Initiates idempotent provider refunds in live mode, or records simulated refunds in the default mode. */
    private void initiateRefunds(Order order) {
        for (PaymentTransaction payment : paymentTransactionRepository.findByOrderIdAndStatusInForUpdate(
                order.getId(), java.util.List.of(PaymentStatus.SUCCEEDED))) {
            if (payment.getPaymentMethod() == com.amazon.mvp.enums.PaymentMethod.COD) {
                continue;
            }
            if (razorpayEnabled) {
                if (payment.getProviderPaymentId() == null) {
                    payment.setStatus(PaymentStatus.RECONCILIATION);
                    payment.setFailureReason("Captured payment has no Razorpay reference; refund needs manual review");
                    payment.setProcessedAt(java.time.LocalDateTime.now());
                    paymentTransactionRepository.save(payment);
                    continue;
                }
                // Persist an idempotent refund command with cancellation before contacting the provider.
                // The scheduled dispatcher calls Razorpay outside this order transaction and retries outages.
                payment.setStatus(PaymentStatus.REFUND_INITIATED);
                payment.setRefundAttemptCount(0);
                payment.setRefundNextAttemptAt(java.time.LocalDateTime.now());
                payment.setRefundLeaseUntil(null);
            } else {
                payment.setStatus(PaymentStatus.REFUND_INITIATED);
            }
            payment.setProcessedAt(java.time.LocalDateTime.now());
            paymentTransactionRepository.save(payment);
        }
    }

    /** Marks uncollected cash-on-delivery attempts cancelled without creating a refund. */
    private void cancelUncollectedCod(Order order) {
        for (PaymentTransaction payment : paymentTransactionRepository.findByOrderIdAndStatusInForUpdate(
                order.getId(), java.util.List.of(PaymentStatus.COLLECTION_PENDING))) {
            payment.setStatus(PaymentStatus.CANCELLED);
            payment.setProcessedAt(java.time.LocalDateTime.now());
            paymentTransactionRepository.save(payment);
        }
    }

    private Order getOrderEntityForUserForUpdate(Long orderId, User user) {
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

    @Override
    public Order getOrderEntityForUser(Long orderId, User user) {
        if (orderId == null || orderId <= 0) {
            throw new BadRequestException("Order ID must be positive");
        }
        if (user.getRole() == Role.ADMIN) {
            return orderRepository.findById(orderId)
                    .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        }
        return orderRepository.findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
    }

    @Override
    public OrderSummaryDto toOrderSummaryDto(Order order) {
        List<Long> orderIds = List.of(order.getId());
        OrderItemQuantityView summary = orderRepository.sumItemQuantitiesByOrderIds(orderIds).stream()
                .findFirst().orElse(null);
        OrderSummaryPrimaryItemView primaryItem = orderRepository.findPrimaryItemsByOrderIds(orderIds).stream()
                .findFirst().orElse(null);
        OrderPaymentSummaryView payment = paymentTransactionRepository.findOrderPaymentSummaries(orderIds).stream()
                .findFirst().orElse(null);
        return buildOrderSummaryDto(order, summary == null ? 0 : Math.toIntExact(summary.getItemCount()),
                summary == null ? null : summary.getCustomerName(), primaryItem, payment);
    }

    private OrderSummaryDto buildOrderSummaryDto(
            Order order, int itemCount, String customerName,
            OrderSummaryPrimaryItemView primaryItem, OrderPaymentSummaryView payment) {
        return OrderSummaryDto.builder()
                .id(order.getId())
                .orderNumber(order.getOrderNumber())
                .customerName(customerName)
                .status(order.getStatus())
                .itemCount(itemCount)
                .grandTotal(order.getGrandTotal())
                .couponCode(order.getCouponCode())
                .discountAmount(order.getDiscountAmount())
                .createdAt(order.getCreatedAt())
                .paymentMethod(payment == null ? null : payment.getPaymentMethod())
                .paymentStatus(payment == null ? null : payment.getPaymentStatus())
                .primaryItemTitle(primaryItem == null ? null : primaryItem.getPrimaryItemTitle())
                .primaryItemImageUrl(primaryItem == null ? null : primaryItem.getPrimaryItemImageUrl())
                .shippingCarrier(order.getShippingCarrier())
                .trackingNumber(order.getTrackingNumber())
                .trackingUrl(order.getTrackingUrl())
                .shippedAt(order.getShippedAt())
                .deliveredAt(order.getDeliveredAt())
                .build();
    }

    @Override
    public Page<OrderSummaryDto> toOrderSummaryDtos(Page<Order> orders) {
        var orderIds = orders.getContent().stream().map(Order::getId).toList();
        if (orderIds.isEmpty()) {
            return orders.map(order -> toOrderSummaryDto(order, 0));
        }
        List<OrderItemQuantityView> summaries = orderRepository.sumItemQuantitiesByOrderIds(orderIds);
        Map<Long, Integer> itemCounts = summaries.stream()
                .collect(Collectors.toMap(
                        row -> row.getOrderId(),
                        row -> Math.toIntExact(row.getItemCount())));
        Map<Long, String> customerNames = summaries.stream()
                .collect(Collectors.toMap(OrderItemQuantityView::getOrderId,
                        OrderItemQuantityView::getCustomerName));
        Map<Long, OrderSummaryPrimaryItemView> primaryItems = orderRepository
                .findPrimaryItemsByOrderIds(orderIds).stream()
                .collect(Collectors.toMap(OrderSummaryPrimaryItemView::getOrderId, item -> item));
        Map<Long, OrderPaymentSummaryView> paymentsByOrder = new java.util.HashMap<>();
        paymentTransactionRepository.findOrderPaymentSummaries(orderIds).forEach(payment ->
                paymentsByOrder.putIfAbsent(payment.getOrderId(), payment));
        return orders.map(order -> buildOrderSummaryDto(
                order,
                itemCounts.getOrDefault(order.getId(), 0),
                customerNames.get(order.getId()),
                primaryItems.get(order.getId()),
                paymentsByOrder.get(order.getId())));
    }

    private OrderSummaryDto toOrderSummaryDto(Order order, int itemCount) {
        return buildOrderSummaryDto(order, itemCount, null, null, null);
    }

    @Override
    public OrderItemDto toOrderItemDto(OrderItem item) {
        return mapOrderItemDto(item);
    }
}
