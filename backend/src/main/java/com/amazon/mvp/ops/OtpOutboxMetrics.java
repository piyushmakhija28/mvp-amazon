package com.amazon.mvp.ops;

import com.amazon.mvp.enums.OtpDeliveryStatus;
import com.amazon.mvp.enums.PaymentStatus;
import com.amazon.mvp.repository.OtpDeliveryOutboxRepository;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Bounded-cardinality database gauges for production notification and payment operations. */
@Component
@Profile("prod")
public class OtpOutboxMetrics implements MeterBinder {

    private static final List<OtpDeliveryStatus> ACTIVE_STATUSES =
            List.of(OtpDeliveryStatus.PENDING, OtpDeliveryStatus.PROCESSING);

    private final OtpDeliveryOutboxRepository repository;
    private final PaymentTransactionRepository paymentRepository;

    public OtpOutboxMetrics(OtpDeliveryOutboxRepository repository, PaymentTransactionRepository paymentRepository) {
        this.repository = repository;
        this.paymentRepository = paymentRepository;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        for (OtpDeliveryStatus status : OtpDeliveryStatus.values()) {
            Gauge.builder("app.otp.outbox.records", repository, repo -> repo.countByStatus(status))
                    .description("Current OTP email outbox rows by lifecycle status")
                    .tag("status", status.name().toLowerCase(java.util.Locale.ROOT))
                    .register(registry);
        }
        Gauge.builder("app.otp.outbox.oldest_pending_age_seconds", repository, repo ->
                        repo.findFirstByStatusInOrderByCreatedAtAsc(ACTIVE_STATUSES)
                                .map(row -> Math.max(0, Duration.between(row.getCreatedAt(), LocalDateTime.now()).toSeconds()))
                                .orElse(0L))
                .description("Age of the oldest pending or leased OTP email outbox row")
                .register(registry);
        Gauge.builder("app.razorpay.refunds.awaiting_provider_submission", paymentRepository,
                        payments -> payments.countByStatusAndProviderPaymentIdIsNotNullAndProviderRefundIdIsNull(
                                PaymentStatus.REFUND_INITIATED))
                .description("Refunds durably queued and awaiting provider acceptance")
                .register(registry);
        Gauge.builder("app.razorpay.refunds.oldest_pending_age_seconds", paymentRepository, payments ->
                        payments.findFirstByStatusAndProviderPaymentIdIsNotNullAndProviderRefundIdIsNullOrderByCreatedAtAsc(
                                        PaymentStatus.REFUND_INITIATED)
                                .map(payment -> Math.max(0,
                                        Duration.between(payment.getCreatedAt(), LocalDateTime.now()).toSeconds()))
                                .orElse(0L))
                .description("Age of the oldest durable refund awaiting provider acceptance")
                .register(registry);
        Gauge.builder("app.payment.reconciliation_required", paymentRepository,
                        payments -> payments.countByStatus(PaymentStatus.RECONCILIATION))
                .description("Payment records requiring manual reconciliation")
                .register(registry);
    }
}
