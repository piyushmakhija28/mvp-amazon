package com.amazon.mvp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound server-authoritative checkout quote detailing subtotal, GST, shipping, coupon discount, and payable total.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OrderQuoteDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private BigDecimal subtotal;
    private BigDecimal gstAmount;
    private BigDecimal shippingFee;
    private String couponCode;
    private String couponDescription;
    private BigDecimal discountAmount;
    private BigDecimal grandTotal;
}
