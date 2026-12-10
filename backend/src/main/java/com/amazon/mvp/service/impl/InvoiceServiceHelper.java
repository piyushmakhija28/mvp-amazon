package com.amazon.mvp.service.impl;

import com.amazon.mvp.dto.InvoiceDto;
import com.amazon.mvp.dto.OrderItemDto;
import com.amazon.mvp.entity.Invoice;
import com.amazon.mvp.entity.InvoiceLine;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.OrderServices;
import com.lowagie.text.Font;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import java.awt.Color;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Abstract helper providing invoice eligibility checks, DTO mapping, and OpenPDF table rendering for InvoiceServicesImpl.
 */
abstract class InvoiceServiceHelper {

    protected static final DateTimeFormatter INVOICE_DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");
    protected static final Color HEADER_BG = new Color(19, 25, 33);
    protected static final Color SUBHEADER_BG = new Color(243, 244, 246);
    protected static final Color BORDER_COLOR = new Color(209, 213, 219);
    protected static final Color ACCENT_TEXT = new Color(255, 153, 0);

    protected final OrderServices orderServices;
    protected final OrderRepository orderRepository;
    protected final InvoiceIssuanceService invoiceIssuanceService;

    /**
     * Constructs InvoiceServiceHelper with order dependencies and seller tax metadata.
     *
     * @param orderServices   order service
     * @param orderRepository order repository
     * @param sellerName      legal seller name
     * @param gstin           seller GSTIN registration number
     * @param sellerAddress   seller registered address
     */
    protected InvoiceServiceHelper(
            OrderServices orderServices,
            OrderRepository orderRepository,
            InvoiceIssuanceService invoiceIssuanceService) {
        this.orderServices = orderServices;
        this.orderRepository = orderRepository;
        this.invoiceIssuanceService = invoiceIssuanceService;
    }

    /**
     * Loads an order owned by the current user, verifies invoice eligibility, and assigns an invoice number if absent.
     *
     * @param orderId order identifier
     * @return eligible Order entity
     */
    protected Invoice loadOrCreateInvoice(Long orderId) {
        User currentUser = SecurityUtils.getCurrentUser();
        orderServices.getOrderEntityForUser(orderId, currentUser);
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        var existing = invoiceIssuanceService.findExistingFor(orderId);
        if (existing.isPresent()) {
            return existing.get();
        }
        if (!order.getStatus().isInvoiceEligible()) {
            throw new BusinessConflictException(
                    "GST invoice is only available for paid, confirmed, shipped, or delivered orders");
        }
        return invoiceIssuanceService.issueFor(order);
    }

    /**
     * Maps an eligible Order entity into an InvoiceDto.
     *
     * @param order eligible Order entity
     * @return mapped InvoiceDto
     */
    protected InvoiceDto toInvoiceDto(Invoice invoice) {
        Order order = invoice.getOrder();
        return InvoiceDto.builder()
                .invoiceNumber(invoice.getInvoiceNumber())
                .orderId(order.getId())
                .orderNumber(order.getOrderNumber())
                .gstin(invoice.getGstin())
                .sellerName(invoice.getSellerName())
                .sellerAddress(invoice.getSellerAddress())
                .buyerName(invoice.getBuyerName())
                .buyerPhone(invoice.getBuyerPhone())
                .shippingAddress(invoice.getShippingAddress())
                .placeOfSupply(invoice.getPlaceOfSupply())
                .subtotal(invoice.getSubtotal())
                .cgstAmount(invoice.getCgstAmount())
                .sgstAmount(invoice.getSgstAmount())
                .igstAmount(invoice.getIgstAmount())
                .shippingFee(invoice.getShippingFee())
                .grandTotal(invoice.getGrandTotal())
                .issuedAt(invoice.getIssuedAt())
                .downloadUrl("/api/v1/invoices/" + order.getId() + "/pdf")
                .items(invoice.getLines().stream().map(this::toInvoiceLineDto).toList())
                .build();
    }

    private OrderItemDto toInvoiceLineDto(InvoiceLine line) {
        return OrderItemDto.builder()
                .id(line.getId())
                .productId(line.getProductId())
                .productTitle(line.getProductTitle())
                .sku(line.getSku())
                .imageUrl(line.getImageUrl())
                .quantity(line.getQuantity())
                .unitPrice(line.getUnitPrice())
                .taxableAmount(line.getTaxableAmount())
                .gstRatePercent(line.getGstRatePercent())
                .hsnCode(line.getHsnCode())
                .cgstRatePercent(line.getCgstRatePercent())
                .sgstRatePercent(line.getSgstRatePercent())
                .igstRatePercent(line.getIgstRatePercent())
                .gstAmount(line.getGstAmount())
                .cgstAmount(line.getCgstAmount())
                .sgstAmount(line.getSgstAmount())
                .igstAmount(line.getIgstAmount())
                .lineTotal(line.getLineTotal())
                .build();
    }

    /**
     * Formats a single-line shipping address string from order snapshot fields.
     *
     * @param order order entity
     * @return formatted shipping address
     */
    /**
     * Appends a styled header cell to an OpenPDF table.
     *
     * @param table     target PdfPTable
     * @param text      header label
     * @param font      header font
     * @param alignment horizontal alignment
     */
    protected void addTableHeaderCell(PdfPTable table, String text, Font font, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(SUBHEADER_BG);
        cell.setBorderColor(BORDER_COLOR);
        cell.setPadding(7);
        cell.setHorizontalAlignment(alignment);
        table.addCell(cell);
    }

    /**
     * Appends a styled body cell to an OpenPDF table.
     *
     * @param table     target PdfPTable
     * @param text      cell text
     * @param font      body font
     * @param alignment horizontal alignment
     */
    protected void addBodyCell(PdfPTable table, String text, Font font, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorderColor(BORDER_COLOR);
        cell.setPadding(6);
        cell.setHorizontalAlignment(alignment);
        table.addCell(cell);
    }

    /**
     * Appends a two-column totals summary row to an OpenPDF table.
     *
     * @param table     target PdfPTable
     * @param label     row label
     * @param value     formatted currency value
     * @param labelFont label font
     * @param valueFont value font
     * @param highlight whether to shade the row background
     */
    protected void addSummaryRow(
            PdfPTable table,
            String label,
            String value,
            Font labelFont,
            Font valueFont,
            boolean highlight) {
        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        labelCell.setBorderColor(BORDER_COLOR);
        labelCell.setPadding(6);
        if (highlight) {
            labelCell.setBackgroundColor(SUBHEADER_BG);
        }
        table.addCell(labelCell);

        PdfPCell valueCell = new PdfPCell(new Phrase(value, valueFont));
        valueCell.setBorderColor(BORDER_COLOR);
        valueCell.setPadding(6);
        valueCell.setHorizontalAlignment(com.lowagie.text.Element.ALIGN_RIGHT);
        if (highlight) {
            valueCell.setBackgroundColor(SUBHEADER_BG);
        }
        table.addCell(valueCell);
    }

    /**
     * Formats a monetary amount with INR currency prefix.
     *
     * @param amount decimal amount
     * @return formatted INR string
     */
    protected String formatInr(BigDecimal amount) {
        return "INR " + (amount != null ? amount.toPlainString() : "0.00");
    }
}
