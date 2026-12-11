package com.amazon.mvp.service.impl;

import com.amazon.mvp.dto.OrderDto;
import com.amazon.mvp.dto.OrderItemDto;
import com.amazon.mvp.dto.OrderTimelineDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.OrderItem;
import com.amazon.mvp.entity.OrderTimeline;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.OrderTimelineRepository;
import com.amazon.mvp.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * Abstract helper providing GST constants, inventory restoration, and order DTO mapping for OrderServicesImpl.
 */
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
abstract class OrderServiceHelper {

    protected static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("499.00");
    protected static final BigDecimal STANDARD_SHIPPING_FEE = new BigDecimal("49.00");
    protected static final int MAX_PAGE_SIZE = 100;

    protected final OrderRepository orderRepository;
    protected final ProductRepository productRepository;
    protected final OrderTimelineRepository orderTimelineRepository;

    /**
     * Maps an Order entity into a full OrderDto.
     *
     * @param order persistent Order entity
     * @return mapped OrderDto
     */
    protected OrderDto toOrderDto(Order order) {
        List<OrderItemDto> itemDtos = order.getItems().stream()
                .map(this::mapOrderItemDto)
                .toList();
        List<OrderTimelineDto> timelineDtos = orderTimelineRepository
                .findByOrderIdOrderByChangedAtAscIdAsc(order.getId()).stream()
                .map(this::mapOrderTimelineDto)
                .toList();
        return OrderDto.builder()
                .id(order.getId())
                .orderNumber(order.getOrderNumber())
                .status(order.getStatus())
                .subtotal(order.getSubtotal())
                .cgstAmount(order.getCgstAmount())
                .sgstAmount(order.getSgstAmount())
                .igstAmount(order.getIgstAmount())
                .shippingFee(order.getShippingFee())
                .grandTotal(order.getGrandTotal())
                .couponCode(order.getCouponCode())
                .discountAmount(order.getDiscountAmount())
                .shippingFullName(order.getShippingFullName())
                .shippingPhone(order.getShippingPhone())
                .shippingLine1(order.getShippingLine1())
                .shippingLine2(order.getShippingLine2())
                .shippingCity(order.getShippingCity())
                .shippingState(order.getShippingState())
                .shippingPostalCode(order.getShippingPostalCode())
                .shippingCountry(order.getShippingCountry())
                .deliveryNotes(order.getDeliveryNotes())
                .statusNote(order.getStatusNote())
                .invoiceNumber(order.getInvoiceNumber())
                .shippingCarrier(order.getShippingCarrier())
                .trackingNumber(order.getTrackingNumber())
                .trackingUrl(order.getTrackingUrl())
                .shippedAt(order.getShippedAt())
                .deliveredAt(order.getDeliveredAt())
                .items(itemDtos)
                .timeline(timelineDtos)
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }

    private OrderTimelineDto mapOrderTimelineDto(OrderTimeline entry) {
        return OrderTimelineDto.builder()
                .status(entry.getStatus())
                .note(entry.getNote())
                .changedAt(entry.getChangedAt())
                .build();
    }

    /**
     * Maps an OrderItem entity into an OrderItemDto.
     *
     * @param item persistent OrderItem entity
     * @return mapped OrderItemDto
     */
    protected OrderItemDto mapOrderItemDto(OrderItem item) {
        return OrderItemDto.builder()
                .id(item.getId())
                .productId(item.getProduct().getId())
                .productTitle(item.getProductTitle())
                .sku(item.getSku())
                .imageUrl(item.getImageUrl())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .taxableAmount(item.getTaxableAmount())
                .gstRatePercent(item.getGstRatePercent())
                .hsnCode(item.getHsnCode())
                .cgstRatePercent(item.getCgstRatePercent())
                .sgstRatePercent(item.getSgstRatePercent())
                .igstRatePercent(item.getIgstRatePercent())
                .gstAmount(item.getGstAmount())
                .cgstAmount(item.getCgstAmount())
                .sgstAmount(item.getSgstAmount())
                .igstAmount(item.getIgstAmount())
                .lineTotal(item.getLineTotal())
                .build();
    }

    /**
     * Generates a unique human-readable order number prefixed with AMZ and the current date.
     *
     * @return generated order number
     */
    protected String generateOrderNumber() {
        String dateSegment = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String randomSegment = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "AMZ-" + dateSegment + "-" + randomSegment;
    }
}
