package com.amazon.mvp.service.impl;

import com.amazon.mvp.repository.RefundDispatchView;
import com.amazon.mvp.service.RazorpayGateway;
import java.time.LocalDateTime;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import lombok.extern.slf4j.Slf4j;

/** Dispatches durable refunds outside business transactions with leases and bounded idempotent retries. */
@Component
@ConditionalOnProperty(prefix = "app.payment.razorpay", name = "enabled", havingValue = "true")
@Slf4j
public class RazorpayRefundDispatcher {

    private final RazorpayRefundStateService stateService;
    private final RazorpayGateway gateway;

    public RazorpayRefundDispatcher(RazorpayRefundStateService stateService, RazorpayGateway gateway) {
        this.stateService = stateService;
        this.gateway = gateway;
    }

    @Scheduled(fixedDelayString = "${app.payment.razorpay.refund-poll-interval-ms:5000}")
    public void dispatchDueRefunds() {
        LocalDateTime now = LocalDateTime.now();
        for (Long id : stateService.claimDueBatch(now)) {
            dispatchOne(id);
        }
    }

    private void dispatchOne(Long id) {
        RefundDispatchView request = stateService.getDispatch(id).orElse(null);
        if (request == null) {
            return;
        }
        try {
            long amountMinor = request.getAmount().movePointRight(2).longValueExact();
            RazorpayGateway.ProviderRefund refund = gateway.refundPayment(
                    request.getProviderPaymentId(), amountMinor, request.getCurrency(),
                    "refund-" + request.getTransactionId());
            stateService.markSubmitted(id, refund, LocalDateTime.now());
        } catch (RuntimeException exception) {
            stateService.markAttemptFailed(id, exception.getClass().getSimpleName(), LocalDateTime.now());
            log.warn("Razorpay refund dispatch failed paymentId={} failureType={}",
                    id, exception.getClass().getSimpleName());
        }
    }
}
