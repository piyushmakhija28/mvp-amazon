package com.amazon.mvp.service.impl;

import com.amazon.mvp.entity.PaymentTransaction;
import com.amazon.mvp.enums.PaymentStatus;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.repository.RefundDispatchView;
import com.amazon.mvp.service.RazorpayGateway;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Short database transactions around durable refund claims and provider outcomes. */
@Service
class RazorpayRefundStateService {

    static final int MAX_ATTEMPTS = 8;
    private static final int BATCH_SIZE = 20;
    private static final long LEASE_SECONDS = 60;
    private static final int MAX_ERROR_LENGTH = 255;

    private final PaymentTransactionRepository repository;

    RazorpayRefundStateService(PaymentTransactionRepository repository) {
        this.repository = repository;
    }

    @Transactional
    List<Long> claimDueBatch(LocalDateTime now) {
        repository.findExhaustedRefundDispatchesForUpdate(
                        PaymentStatus.REFUND_INITIATED, MAX_ATTEMPTS, now, PageRequest.of(0, BATCH_SIZE))
                .forEach(payment -> {
                    payment.setStatus(PaymentStatus.RECONCILIATION);
                    payment.setRefundLeaseUntil(null);
                    payment.setRefundNextAttemptAt(null);
                    payment.setFailureReason("Provider refund dispatch exhausted retries; manual reconciliation required");
                    payment.setProcessedAt(now);
                });

        List<PaymentTransaction> due = repository.findDueRefundDispatchesForUpdate(
                PaymentStatus.REFUND_INITIATED, MAX_ATTEMPTS, now, PageRequest.of(0, BATCH_SIZE));
        due.forEach(payment -> {
            payment.setRefundAttemptCount(payment.getRefundAttemptCount() + 1);
            payment.setRefundLeaseUntil(now.plusSeconds(LEASE_SECONDS));
        });
        return due.stream().map(PaymentTransaction::getId).toList();
    }

    @Transactional(readOnly = true)
    Optional<RefundDispatchView> getDispatch(Long id) {
        return repository.findRefundDispatchById(id, PaymentStatus.REFUND_INITIATED);
    }

    @Transactional
    void markSubmitted(Long id, RazorpayGateway.ProviderRefund refund, LocalDateTime now) {
        repository.findByIdForUpdate(id).ifPresent(payment -> {
            if (payment.getStatus() != PaymentStatus.REFUND_INITIATED || payment.getProviderRefundId() != null) {
                return;
            }
            long expectedAmount = payment.getAmount().movePointRight(2).longValueExact();
            if (refund == null || refund.id() == null || refund.paymentId() == null || refund.currency() == null
                    || !refund.paymentId().equals(payment.getProviderPaymentId())
                    || refund.amountMinor() != expectedAmount
                    || !refund.currency().equals(payment.getCurrency())
                    || !"pending".equalsIgnoreCase(refund.status())
                            && !"processed".equalsIgnoreCase(refund.status())) {
                payment.setStatus(PaymentStatus.RECONCILIATION);
                payment.setFailureReason("Razorpay returned a refund that does not match the captured payment");
                payment.setProcessedAt(now);
            } else {
                payment.setProviderRefundId(refund.id());
                payment.setRefundNextAttemptAt(null);
                payment.setFailureReason(null);
                payment.setProcessedAt(now);
                if ("processed".equalsIgnoreCase(refund.status())) {
                    payment.setStatus(PaymentStatus.REFUNDED);
                }
            }
            payment.setRefundLeaseUntil(null);
        });
    }

    @Transactional
    void markAttemptFailed(Long id, String failureType, LocalDateTime now) {
        repository.findByIdForUpdate(id).ifPresent(payment -> {
            if (payment.getStatus() != PaymentStatus.REFUND_INITIATED || payment.getProviderRefundId() != null) {
                return;
            }
            payment.setRefundLeaseUntil(null);
            payment.setFailureReason(safeFailureReason(failureType));
            if (payment.getRefundAttemptCount() >= MAX_ATTEMPTS) {
                payment.setStatus(PaymentStatus.RECONCILIATION);
                payment.setRefundNextAttemptAt(null);
                payment.setFailureReason(
                        "Provider refund dispatch exhausted retries; manual reconciliation required");
                payment.setProcessedAt(now);
            } else {
                long exponent = Math.min(Math.max(0, payment.getRefundAttemptCount() - 1), 10);
                long retrySeconds = Math.min(30L << exponent, 21_600L);
                payment.setRefundNextAttemptAt(now.plusSeconds(retrySeconds));
            }
        });
    }

    private String safeFailureReason(String failureType) {
        String reason = "Refund dispatch failed: "
                + (failureType == null || failureType.isBlank() ? "UnknownFailure" : failureType);
        return reason.substring(0, Math.min(MAX_ERROR_LENGTH, reason.length()));
    }
}
