package com.amazon.mvp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing a single line item within an order.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OrderItemDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long productId;
    private String productTitle;
    private String sku;
    private String imageUrl;
    private int quantity;
    private BigDecimal unitPrice;
    private BigDecimal taxableAmount;
    private BigDecimal gstRatePercent;
    private String hsnCode;
    private BigDecimal cgstRatePercent;
    private BigDecimal sgstRatePercent;
    private BigDecimal igstRatePercent;
    private BigDecimal gstAmount;
    private BigDecimal cgstAmount;
    private BigDecimal sgstAmount;
    private BigDecimal igstAmount;
    private BigDecimal lineTotal;
}
