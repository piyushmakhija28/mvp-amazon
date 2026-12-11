package com.amazon.mvp.dto;

import com.amazon.mvp.enums.OrderStatus;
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
 * Outbound full detail DTO for a customer order including totals, shipping snapshot, and line items.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OrderDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String orderNumber;
    private OrderStatus status;
    private BigDecimal subtotal;
    private BigDecimal cgstAmount;
    private BigDecimal sgstAmount;
    private BigDecimal igstAmount;
    private BigDecimal shippingFee;
    private BigDecimal grandTotal;
    private String couponCode;
    private BigDecimal discountAmount;
    private String shippingFullName;
    private String shippingPhone;
    private String shippingLine1;
    private String shippingLine2;
    private String shippingCity;
    private String shippingState;
    private String shippingPostalCode;
    private String shippingCountry;
    private String deliveryNotes;
    private String statusNote;
    private String invoiceNumber;
    private String shippingCarrier;
    private String trackingNumber;
    private String trackingUrl;
    private LocalDateTime shippedAt;
    private LocalDateTime deliveredAt;
    private List<OrderItemDto> items;
    private List<OrderTimelineDto> timeline;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
