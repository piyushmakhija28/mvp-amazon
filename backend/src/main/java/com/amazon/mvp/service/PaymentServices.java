package com.amazon.mvp.service;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.PaymentDto;
import com.amazon.mvp.dto.PaymentConfigurationDto;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.form.PaymentVerifyForm;
import com.amazon.mvp.form.RazorpayPaymentVerifyForm;
import com.amazon.mvp.service.RazorpayGateway.ProviderPayment;
import com.amazon.mvp.service.RazorpayGateway.ProviderRefund;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service contract implementing the simulated payment gateway with idempotency, OTP challenges, and stock deduction.
 */
public interface PaymentServices {

    /** Returns the enabled payment experience without exposing provider credentials. */
    ApiResponseDto<PaymentConfigurationDto> getConfiguration();

    /**
     * Initiates a simulated payment for an order, returning an OTP challenge for online methods or instant confirmation for COD.
     *
     * @param form payment initiation payload
     * @return API response containing PaymentDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<PaymentDto> initiatePayment(PaymentInitiateForm form);

    /**
     * Verifies a pending payment transaction with OTP and simulated gateway outcome, updating order status and stock.
     *
     * @param form payment verification payload
     * @return API response containing updated PaymentDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<PaymentDto> verifyPayment(PaymentVerifyForm form);

    /** Verifies a Razorpay checkout signature and the provider-reported captured payment before settlement. */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<PaymentDto> verifyRazorpayPayment(RazorpayPaymentVerifyForm form);

    /** Applies a captured or failed provider event after signature verification and durable event deduplication. */
    void applyRazorpayWebhook(String eventType, ProviderPayment providerPayment);

    /** Applies a refund completion/failure notification after provider signature verification. */
    void applyRazorpayRefundWebhook(String eventType, ProviderRefund providerRefund);

    /**
     * Retrieves the status and metadata of a payment transaction.
     *
     * @param transactionId public transaction identifier
     * @return API response containing PaymentDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<PaymentDto> getPaymentStatus(String transactionId);
}
