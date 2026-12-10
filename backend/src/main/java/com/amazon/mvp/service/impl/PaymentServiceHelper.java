package com.amazon.mvp.service.impl;

import com.amazon.mvp.dto.PaymentDto;
import com.amazon.mvp.dto.RazorpayCheckoutDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.OrderItem;
import com.amazon.mvp.entity.CartItem;
import com.amazon.mvp.entity.PaymentTransaction;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.PaymentStatus;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ForbiddenException;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.CartItemRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.service.OtpDeliveryService;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.security.SecureRandom;

/**
 * Abstract helper providing ownership checks, reservation-aware settlement utilities, instrument masking, and DTO mapping.
 */
abstract class PaymentServiceHelper {

    protected static final int OTP_EXPIRY_MINUTES = 5;
    protected static final SecureRandom SECURE_RANDOM = new SecureRandom();

    protected final PaymentTransactionRepository paymentRepository;
    protected final OrderRepository orderRepository;
    protected final ProductRepository productRepository;
    protected final CartItemRepository cartItemRepository;
    protected final UserRepository userRepository;
    protected final InvoiceIssuanceService invoiceIssuanceService;
    protected final boolean exposeDevOtp;
    protected final PasswordEncoder passwordEncoder;
    protected final OtpDeliveryService otpDeliveryService;

    /**
     * Constructs PaymentServiceHelper with required repositories and OTP configuration.
     *
     * @param paymentRepository payment transaction repository
     * @param orderRepository   order repository
     * @param productRepository product repository
     * @param exposeDevOtp      whether to expose demo OTP hints in responses
     */
    protected PaymentServiceHelper(
            PaymentTransactionRepository paymentRepository,
            OrderRepository orderRepository,
            ProductRepository productRepository,
            CartItemRepository cartItemRepository,
            UserRepository userRepository,
            InvoiceIssuanceService invoiceIssuanceService,
            boolean exposeDevOtp,
            PasswordEncoder passwordEncoder,
            OtpDeliveryService otpDeliveryService) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.cartItemRepository = cartItemRepository;
        this.userRepository = userRepository;
        this.invoiceIssuanceService = invoiceIssuanceService;
        this.exposeDevOtp = exposeDevOtp;
        this.passwordEncoder = passwordEncoder;
        this.otpDeliveryService = otpDeliveryService;
    }

    /**
     * Verifies that the authenticated user owns the payment transaction or holds the ADMIN role.
     *
     * @param tx   payment transaction
     * @param user authenticated user
     */
    protected void verifyOwnership(PaymentTransaction tx, User user) {
        if (user.getRole() != Role.ADMIN && !tx.getUser().getId().equals(user.getId())) {
            throw new ForbiddenException("You do not have permission to access this payment transaction");
        }
    }

    /**
     * Assigns a deterministic invoice number if the order does not already have one.
     *
     * @param order target order
     */
    protected void assignInvoiceNumberIfAbsent(Order order) {
        if (order.getInvoiceNumber() == null || order.getInvoiceNumber().isBlank()) {
            order.setInvoiceNumber("INV-" + order.getOrderNumber());
        }
    }

    /** Clears the owning customer's cart atomically after the order is successfully paid. */
    protected void clearCartAfterSettlement(Order order) {
        Long userId = order.getUser().getId();
        User owner = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new com.amazon.mvp.exception.ResourceNotFoundException("User not found: " + userId));
        for (OrderItem orderedItem : order.getItems()) {
            CartItem cartItem = cartItemRepository.findByUserIdAndProductId(owner.getId(), orderedItem.getProduct().getId())
                    .orElse(null);
            if (cartItem == null) {
                continue;
            }
            if (cartItem.getQuantity() > orderedItem.getQuantity()) {
                cartItem.setQuantity(cartItem.getQuantity() - orderedItem.getQuantity());
                cartItemRepository.save(cartItem);
            } else {
                cartItemRepository.delete(cartItem);
            }
        }
    }

    /**
     * Produces a masked display string for the customer's payment instrument.
     *
     * @param form payment initiation form
     * @return masked instrument string
     */
    protected String maskInstrument(PaymentInitiateForm form) {
        return switch (form.getPaymentMethod()) {
            case CARD -> {
                String last4 = form.getCardLast4();
                String network = form.getCardNetwork() != null ? form.getCardNetwork().toUpperCase() + " " : "";
                yield last4 == null ? "Card payment" : network + "**** **** **** " + last4;
            }
            case UPI -> {
                String upi = form.getUpiId();
                if (upi == null || upi.isBlank()) {
                    yield "UPI payment";
                }
                upi = upi.trim();
                int atIndex = upi.indexOf('@');
                yield atIndex > 2 ? upi.substring(0, 2) + "***" + upi.substring(atIndex) : "***" + upi;
            }
            case NET_BANKING -> form.getBankCode() != null && !form.getBankCode().isBlank()
                    ? form.getBankCode().trim().toUpperCase()
                    : "NETBANKING";
            case COD -> "Cash on Delivery";
        };
    }

    /**
     * Maps a PaymentTransaction entity into an outbound PaymentDto.
     *
     * @param tx payment transaction entity
     * @return mapped PaymentDto
     */
    protected PaymentDto toPaymentDto(PaymentTransaction tx) {
        return toPaymentDto(tx, null);
    }

    /** Maps provider checkout parameters only for provider-backed transactions. */
    protected PaymentDto toPaymentDto(PaymentTransaction tx, RazorpayCheckoutDto razorpayCheckout) {
        boolean requiresOtp = tx.getStatus() == PaymentStatus.OTP_REQUIRED;
        return PaymentDto.builder()
                .transactionId(tx.getTransactionId())
                .orderId(tx.getOrder().getId())
                .orderNumber(tx.getOrder().getOrderNumber())
                .paymentMethod(tx.getPaymentMethod())
                .status(tx.getStatus())
                .amount(tx.getAmount())
                .currency(tx.getCurrency())
                .maskedInstrument(tx.getMaskedInstrument())
                .requiresOtp(requiresOtp)
                .razorpayCheckout(razorpayCheckout)
                .devOtpHint(requiresOtp && exposeDevOtp ? tx.getRawOtpCode() : null)
                .failureReason(tx.getFailureReason())
                .processedAt(tx.getProcessedAt())
                .build();
    }
}
