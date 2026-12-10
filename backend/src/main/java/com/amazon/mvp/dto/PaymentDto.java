package com.amazon.mvp.dto;

import com.amazon.mvp.enums.PaymentMethod;
import com.amazon.mvp.enums.PaymentStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing the state of a simulated payment transaction.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PaymentDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String transactionId;
    private Long orderId;
    private String orderNumber;
    private PaymentMethod paymentMethod;
    private PaymentStatus status;
    private BigDecimal amount;
    private String currency;
    private String maskedInstrument;
    private boolean requiresOtp;
    private RazorpayCheckoutDto razorpayCheckout;
    private String devOtpHint;
    private String failureReason;
    private LocalDateTime processedAt;
}
