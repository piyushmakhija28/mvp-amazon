package com.amazon.mvp.entity;

import jakarta.persistence.Column;
import com.amazon.mvp.enums.PaymentMethod;
import com.amazon.mvp.enums.PaymentStatus;
import java.io.Serializable;
import jakarta.persistence.Entity;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.DynamicUpdate;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Persistent payment transaction record for simulated Card, UPI, NetBanking, and COD payments.
 */
@Entity
@DynamicInsert
@DynamicUpdate
@Table(name = "payment_transactions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentTransaction extends BaseAuditEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id", nullable = false, unique = true, length = 64)
    private String transactionId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PaymentStatus status;

    @Column(name = "amount", nullable = false, precision = 16, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "INR";

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
    private String idempotencyKey;

    @Column(name = "masked_instrument", length = 100)
    private String maskedInstrument;

    /** Provider order created using the server-derived amount; never client supplied. */
    @Column(name = "provider_order_id", unique = true, length = 64)
    private String providerOrderId;

    /** Provider payment ID accepted only after the server verifies its checkout signature and captured state. */
    @Column(name = "provider_payment_id", unique = true, length = 64)
    private String providerPaymentId;

    @Column(name = "provider_refund_id", unique = true, length = 64)
    private String providerRefundId;

    /** Number of durable provider refund dispatch attempts, including attempts interrupted by process death. */
    @Column(name = "refund_attempt_count", nullable = false)
    @Builder.Default
    private int refundAttemptCount = 0;

    /** Earliest time at which the durable refund dispatcher may retry the provider request. */
    @Column(name = "refund_next_attempt_at")
    private LocalDateTime refundNextAttemptAt;

    /** Expiring claim prevents multiple application replicas dispatching the same refund concurrently. */
    @Column(name = "refund_lease_until")
    private LocalDateTime refundLeaseUntil;

    @Column(name = "otp_hash", length = 100)
    private String otpHash;

    @Transient
    private String rawOtpCode;

    @Column(name = "otp_expires_at")
    private LocalDateTime otpExpiresAt;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "processed_at")
    private LocalDateTime processedAt;

    @Column(name = "attempt_count", nullable = false)
    @Builder.Default
    private int attemptCount = 0;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
