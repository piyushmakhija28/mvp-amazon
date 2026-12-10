package com.amazon.mvp.dto;

import com.amazon.mvp.dto.OrderItemDto;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing GST tax invoice metadata and line-item breakdown for an order.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InvoiceDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String invoiceNumber;
    private Long orderId;
    private String orderNumber;
    private String gstin;
    private String sellerName;
    private String sellerAddress;
    private String buyerName;
    private String buyerPhone;
    private String shippingAddress;
    private String placeOfSupply;
    private BigDecimal subtotal;
    private BigDecimal cgstAmount;
    private BigDecimal sgstAmount;
    private BigDecimal igstAmount;
    private BigDecimal shippingFee;
    private BigDecimal grandTotal;
    private LocalDateTime issuedAt;
    private String downloadUrl;
    private List<OrderItemDto> items;
}
