package com.amazon.mvp.service.impl;

import com.amazon.mvp.entity.Invoice;
import com.amazon.mvp.entity.InvoiceLine;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.OrderItem;
import com.amazon.mvp.repository.InvoiceRepository;
import com.amazon.mvp.exception.BusinessConflictException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Creates one durable invoice snapshot inside the transaction that settles or serves an eligible order. */
@Service
class InvoiceIssuanceService {

    private final InvoiceRepository invoiceRepository;
    private final String sellerName;
    private final String gstin;
    private final String sellerAddress;

    InvoiceIssuanceService(
            InvoiceRepository invoiceRepository,
            @Value("${app.invoice.seller-name:Amazon MVP Retail India Pvt. Ltd.}") String sellerName,
            @Value("${app.invoice.gstin:29AABCA1234F1Z5}") String gstin,
            @Value("${app.invoice.seller-address:World Trade Center, Brigade Gateway, Bengaluru, Karnataka 560055}")
                    String sellerAddress) {
        this.invoiceRepository = invoiceRepository;
        this.sellerName = sellerName;
        this.gstin = gstin;
        this.sellerAddress = sellerAddress;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    Optional<Invoice> findExistingFor(Long orderId) {
        return invoiceRepository.findWithLinesByOrderId(orderId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    Invoice issueFor(Order order) {
        Optional<Invoice> existing = findExistingFor(order.getId());
        if (existing.isPresent()) {
            return existing.get();
        }
        if (!order.getStatus().isInvoiceEligible()) {
            throw new BusinessConflictException(
                    "GST invoice is only available for paid, confirmed, shipped, or delivered orders");
        }
        return createInvoice(order);
    }

    private Invoice createInvoice(Order order) {
        if (order.getInvoiceNumber() == null || order.getInvoiceNumber().isBlank()) {
            order.setInvoiceNumber("INV-" + order.getOrderNumber());
        }
        Invoice invoice = Invoice.builder()
                .invoiceNumber(order.getInvoiceNumber())
                .order(order)
                .gstin(gstin)
                .sellerName(sellerName)
                .sellerAddress(sellerAddress)
                .buyerName(order.getShippingFullName())
                .buyerPhone(order.getShippingPhone())
                .shippingAddress(formatShippingAddress(order))
                .placeOfSupply(order.getShippingState())
                .subtotal(order.getSubtotal())
                .cgstAmount(order.getCgstAmount())
                .sgstAmount(order.getSgstAmount())
                .igstAmount(order.getIgstAmount())
                .shippingFee(order.getShippingFee())
                .grandTotal(order.getGrandTotal())
                .issuedAt(LocalDateTime.now())
                .build();

        for (OrderItem item : order.getItems()) {
            BigDecimal taxableAmount = item.getTaxableAmount() != null
                    ? item.getTaxableAmount()
                    : item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
                            .setScale(2, RoundingMode.HALF_UP);
            invoice.addLine(InvoiceLine.builder()
                    .productId(item.getProduct().getId())
                    .productTitle(item.getProductTitle())
                    .sku(item.getSku())
                    .imageUrl(item.getImageUrl())
                    .hsnCode(item.getHsnCode())
                    .quantity(item.getQuantity())
                    .unitPrice(item.getUnitPrice())
                    .taxableAmount(taxableAmount)
                    .gstRatePercent(item.getGstRatePercent() != null ? item.getGstRatePercent() : BigDecimal.ZERO)
                    .cgstRatePercent(item.getCgstRatePercent())
                    .sgstRatePercent(item.getSgstRatePercent())
                    .igstRatePercent(item.getIgstRatePercent())
                    .gstAmount(item.getGstAmount())
                    .cgstAmount(item.getCgstAmount())
                    .sgstAmount(item.getSgstAmount())
                    .igstAmount(item.getIgstAmount())
                    .lineTotal(item.getLineTotal())
                    .build());
        }
        return invoiceRepository.saveAndFlush(invoice);
    }

    private String formatShippingAddress(Order order) {
        StringBuilder builder = new StringBuilder(order.getShippingLine1());
        if (order.getShippingLine2() != null && !order.getShippingLine2().isBlank()) {
            builder.append(", ").append(order.getShippingLine2());
        }
        return builder.append(", ").append(order.getShippingCity())
                .append(", ").append(order.getShippingState())
                .append(" - ").append(order.getShippingPostalCode())
                .append(", ").append(order.getShippingCountry())
                .toString();
    }
}
