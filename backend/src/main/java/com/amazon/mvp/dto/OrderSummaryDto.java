package com.amazon.mvp.dto;

import com.amazon.mvp.enums.OrderStatus;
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
 * Outbound summary DTO for paginated customer and administrative order listings.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OrderSummaryDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String orderNumber;
    private String customerName;
    private OrderStatus status;
    private int itemCount;
    private BigDecimal grandTotal;
    private String couponCode;
    private BigDecimal discountAmount;
    private LocalDateTime createdAt;
    private PaymentMethod paymentMethod;
    private PaymentStatus paymentStatus;
    private String primaryItemTitle;
    private String primaryItemImageUrl;
    private String shippingCarrier;
    private String trackingNumber;
    private String trackingUrl;
    private LocalDateTime shippedAt;
    private LocalDateTime deliveredAt;
}
