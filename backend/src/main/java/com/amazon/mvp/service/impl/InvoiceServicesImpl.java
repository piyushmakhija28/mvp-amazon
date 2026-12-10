package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.InvoiceDto;
import com.amazon.mvp.entity.Invoice;
import com.amazon.mvp.dto.OrderItemDto;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.service.InvoiceServices;
import com.amazon.mvp.service.OrderServices;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service implementation generating GST tax invoice metadata and OpenPDF binary documents for paid or confirmed orders.
 */
@Service
class InvoiceServicesImpl extends InvoiceServiceHelper implements InvoiceServices {

    InvoiceServicesImpl(
            OrderServices orderServices,
            OrderRepository orderRepository,
            InvoiceIssuanceService invoiceIssuanceService) {
        super(orderServices, orderRepository, invoiceIssuanceService);
    }

    @Override
    @Transactional
    public ApiResponseDto<InvoiceDto> getInvoiceSummary(Long orderId) {
        Invoice invoice = loadOrCreateInvoice(orderId);
        return ApiResponseDto.ok(toInvoiceDto(invoice), ServiceMessageConstants.INVOICE_FETCHED, 200);
    }

    @Override
    @Transactional
    public GeneratedInvoicePdf generateInvoicePdf(Long orderId) {
        Invoice persistentInvoice = loadOrCreateInvoice(orderId);
        InvoiceDto invoice = toInvoiceDto(persistentInvoice);

        try (ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(document, outputStream);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, Color.WHITE);
            Font brandSubFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, ACCENT_TEXT);
            Font sectionHeadingFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.DARK_GRAY);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);
            Font boldBodyFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.BLACK);
            Font tableHeaderFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.BLACK);
            Font footerFont = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8, Color.GRAY);

            PdfPTable banner = new PdfPTable(2);
            banner.setWidthPercentage(100);
            banner.setWidths(new float[] {60f, 40f});

            PdfPCell sellerCell = new PdfPCell();
            sellerCell.setBackgroundColor(HEADER_BG);
            sellerCell.setPadding(12);
            sellerCell.setBorderColor(HEADER_BG);
            sellerCell.addElement(new Paragraph("TAX INVOICE", titleFont));
            sellerCell.addElement(new Paragraph(invoice.getSellerName(), brandSubFont));
            Paragraph sellerAddrPara = new Paragraph(invoice.getSellerAddress() + "\nGSTIN: " + invoice.getGstin(),
                    FontFactory.getFont(FontFactory.HELVETICA, 8, Color.LIGHT_GRAY));
            sellerCell.addElement(sellerAddrPara);
            banner.addCell(sellerCell);

            PdfPCell metaCell = new PdfPCell();
            metaCell.setBackgroundColor(HEADER_BG);
            metaCell.setPadding(12);
            metaCell.setBorderColor(HEADER_BG);
            metaCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            Font whiteSmall = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.WHITE);
            Paragraph metaPara = new Paragraph(
                    "Invoice No: " + invoice.getInvoiceNumber() + "\n"
                            + "Order No: " + invoice.getOrderNumber() + "\n"
                            + "Issued At: " + invoice.getIssuedAt().format(INVOICE_DATE_FORMAT) + "\n"
                            + "Currency: INR",
                    whiteSmall);
            metaPara.setAlignment(Element.ALIGN_RIGHT);
            metaCell.addElement(metaPara);
            banner.addCell(metaCell);

            document.add(banner);
            document.add(new Paragraph(" "));

            PdfPTable partiesTable = new PdfPTable(2);
            partiesTable.setWidthPercentage(100);
            partiesTable.setWidths(new float[] {50f, 50f});

            PdfPCell buyerCell = new PdfPCell();
            buyerCell.setPadding(10);
            buyerCell.setBorderColor(BORDER_COLOR);
            buyerCell.addElement(new Paragraph("BILLED & SHIPPED TO", sectionHeadingFont));
            buyerCell.addElement(new Paragraph(invoice.getBuyerName(), boldBodyFont));
            buyerCell.addElement(new Paragraph(invoice.getShippingAddress() + "\nPhone: " + invoice.getBuyerPhone(), bodyFont));
            partiesTable.addCell(buyerCell);

            PdfPCell taxMetaCell = new PdfPCell();
            taxMetaCell.setPadding(10);
            taxMetaCell.setBorderColor(BORDER_COLOR);
            taxMetaCell.addElement(new Paragraph("TAX & SUPPLY DETAILS", sectionHeadingFont));
            taxMetaCell.addElement(new Paragraph(
                    "Seller GSTIN: " + invoice.getGstin() + "\n"
                            + "Place of Supply: " + invoice.getPlaceOfSupply() + "\n"
                            + "Tax amounts and rates are captured at invoice issue.\n"
                            + "Currency: INR",
                    bodyFont));
            partiesTable.addCell(taxMetaCell);

            document.add(partiesTable);
            document.add(new Paragraph(" "));

            PdfPTable itemsTable = new PdfPTable(8);
            itemsTable.setWidthPercentage(100);
            itemsTable.setWidths(new float[] {4f, 27f, 10f, 6f, 12f, 14f, 13f, 14f});

            addTableHeaderCell(itemsTable, "#", tableHeaderFont, Element.ALIGN_CENTER);
            addTableHeaderCell(itemsTable, "Item Description & SKU", tableHeaderFont, Element.ALIGN_LEFT);
            addTableHeaderCell(itemsTable, "HSN", tableHeaderFont, Element.ALIGN_CENTER);
            addTableHeaderCell(itemsTable, "Qty", tableHeaderFont, Element.ALIGN_CENTER);
            addTableHeaderCell(itemsTable, "Unit Price", tableHeaderFont, Element.ALIGN_RIGHT);
            addTableHeaderCell(itemsTable, "GST Rate", tableHeaderFont, Element.ALIGN_RIGHT);
            addTableHeaderCell(itemsTable, "GST Amount", tableHeaderFont, Element.ALIGN_RIGHT);
            addTableHeaderCell(itemsTable, "Line Total", tableHeaderFont, Element.ALIGN_RIGHT);

            List<OrderItemDto> items = invoice.getItems();
            for (int index = 0; index < items.size(); index++) {
                OrderItemDto item = items.get(index);
                addBodyCell(itemsTable, String.valueOf(index + 1), bodyFont, Element.ALIGN_CENTER);
                addBodyCell(itemsTable, item.getProductTitle() + "\nSKU: " + item.getSku(), bodyFont, Element.ALIGN_LEFT);
                addBodyCell(itemsTable, item.getHsnCode() != null ? item.getHsnCode() : "—", bodyFont, Element.ALIGN_CENTER);
                addBodyCell(itemsTable, String.valueOf(item.getQuantity()), bodyFont, Element.ALIGN_CENTER);
                addBodyCell(itemsTable, formatInr(item.getUnitPrice()), bodyFont, Element.ALIGN_RIGHT);
                String lineTaxRate = item.getIgstRatePercent() != null && item.getIgstRatePercent().signum() > 0
                        ? "IGST " + item.getIgstRatePercent().toPlainString() + "%"
                        : "CGST " + item.getCgstRatePercent().toPlainString() + "% + SGST "
                                + item.getSgstRatePercent().toPlainString() + "%";
                addBodyCell(itemsTable, lineTaxRate, bodyFont, Element.ALIGN_RIGHT);
                addBodyCell(itemsTable, formatInr(item.getGstAmount()), bodyFont, Element.ALIGN_RIGHT);
                addBodyCell(itemsTable, formatInr(item.getLineTotal()), boldBodyFont, Element.ALIGN_RIGHT);
            }

            document.add(itemsTable);
            document.add(new Paragraph(" "));

            PdfPTable totalsTable = new PdfPTable(2);
            totalsTable.setWidthPercentage(45);
            totalsTable.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totalsTable.setWidths(new float[] {55f, 45f});

            addSummaryRow(totalsTable, "Taxable Subtotal", formatInr(invoice.getSubtotal()), bodyFont, bodyFont, false);
            if (invoice.getCgstAmount().signum() > 0) {
                addSummaryRow(totalsTable, "CGST", formatInr(invoice.getCgstAmount()), bodyFont, bodyFont, false);
            }
            if (invoice.getSgstAmount().signum() > 0) {
                addSummaryRow(totalsTable, "SGST", formatInr(invoice.getSgstAmount()), bodyFont, bodyFont, false);
            }
            if (invoice.getIgstAmount() != null && invoice.getIgstAmount().signum() > 0) {
                addSummaryRow(totalsTable, "IGST", formatInr(invoice.getIgstAmount()), bodyFont, bodyFont, false);
            }
            addSummaryRow(totalsTable, "Shipping Fee", formatInr(invoice.getShippingFee()), bodyFont, bodyFont, false);
            addSummaryRow(totalsTable, "Grand Total", formatInr(invoice.getGrandTotal()), boldBodyFont, boldBodyFont, true);

            document.add(totalsTable);
            document.add(new Paragraph(" "));

            Paragraph footer = new Paragraph(
                    "This is a computer-generated GST tax invoice issued by " + invoice.getSellerName()
                            + " and does not require a physical signature.",
                    footerFont);
            footer.setAlignment(Element.ALIGN_CENTER);
            document.add(footer);

            document.close();
            return new GeneratedInvoicePdf(invoice.getOrderNumber(), outputStream.toByteArray());
        } catch (DocumentException | java.io.IOException ex) {
            throw new IllegalStateException("Failed to generate GST invoice PDF", ex);
        }
    }
}
