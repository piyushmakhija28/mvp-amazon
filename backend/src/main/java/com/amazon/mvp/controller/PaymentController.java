package com.amazon.mvp.controller;

import com.amazon.mvp.service.PaymentServices;
import com.amazon.mvp.service.RazorpayWebhookHandler;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.validation.ValidationSequence;
import com.amazon.mvp.dto.PaymentDto;
import com.amazon.mvp.dto.PaymentConfigurationDto;
import com.amazon.mvp.form.PaymentInitiateForm;
import com.amazon.mvp.form.PaymentVerifyForm;
import com.amazon.mvp.form.RazorpayPaymentVerifyForm;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing simulator and optional Razorpay checkout, webhook, and payment status endpoints.
 */
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Configurable simulated or Razorpay online payments and COD")
public class PaymentController {

    private final PaymentServices PaymentServices;
    private final RazorpayWebhookHandler razorpayWebhookService;

    /** Returns the active checkout mode; provider credentials are never included. */
    @GetMapping("/config")
    @Operation(summary = "Get public payment capabilities")
    public ResponseEntity<ApiResponseDto<PaymentConfigurationDto>> getConfiguration() {
        ApiResponseDto<PaymentConfigurationDto> response = PaymentServices.getConfiguration();
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Initiates a payment transaction for an order using configured provider mode.
     *
     * @param form validated payment initiation form
     * @return wrapped PaymentDto with HTTP 201
     */
    @PostMapping("/initiate")
    @Operation(summary = "Initiate payment")
    public ResponseEntity<ApiResponseDto<PaymentDto>> initiatePayment(
            @RequestBody @Validated(ValidationSequence.class) PaymentInitiateForm form) {
        ApiResponseDto<PaymentDto> response = PaymentServices.initiatePayment(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Verifies a pending simulated payment transaction with OTP and simulated outcome.
     *
     * @param form validated payment verification form
     * @return wrapped PaymentDto
     */
    @PostMapping({"/verify", "/confirm"})
    @Operation(summary = "Verify simulated payment with OTP and outcome")
    public ResponseEntity<ApiResponseDto<PaymentDto>> verifyPayment(
            @RequestBody @Validated(ValidationSequence.class) PaymentVerifyForm form) {
        ApiResponseDto<PaymentDto> response = PaymentServices.verifyPayment(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /** Confirms a Razorpay Standard Checkout result against the provider and server-side order record. */
    @PostMapping("/verify/razorpay")
    @Operation(summary = "Verify and settle a Razorpay checkout payment")
    public ResponseEntity<ApiResponseDto<PaymentDto>> verifyRazorpayPayment(
            @RequestBody @Validated(ValidationSequence.class) RazorpayPaymentVerifyForm form) {
        ApiResponseDto<PaymentDto> response = PaymentServices.verifyRazorpayPayment(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /** Receives Razorpay's raw-body signed webhook; duplicate event IDs are acknowledged idempotently. */
    @PostMapping(value = "/webhooks/razorpay", consumes = "application/json")
    @Operation(summary = "Receive a signed Razorpay payment webhook")
    public ResponseEntity<Void> receiveRazorpayWebhook(
            @RequestHeader("X-Razorpay-Event-Id") String eventId,
            @RequestHeader("X-Razorpay-Signature") String signature,
            @RequestBody byte[] rawBody) {
        razorpayWebhookService.accept(eventId, signature, rawBody);
        return ResponseEntity.ok().build();
    }

    /**
     * Retrieves the status and details of a payment transaction.
     *
     * @param transactionId public transaction identifier
     * @return wrapped PaymentDto
     */
    @GetMapping("/{transactionId}")
    @Operation(summary = "Get payment transaction status")
    public ResponseEntity<ApiResponseDto<PaymentDto>> getPaymentStatus(@PathVariable String transactionId) {
        ApiResponseDto<PaymentDto> response = PaymentServices.getPaymentStatus(transactionId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }
}
