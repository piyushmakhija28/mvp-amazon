package com.amazon.mvp.controller;

import com.amazon.mvp.service.InvoiceServices;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.InvoiceDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing GST tax invoice JSON metadata and downloadable OpenPDF binary endpoints.
 */
@RestController
@RequestMapping("/api/v1/invoices")
@RequiredArgsConstructor
@Tag(name = "Invoices", description = "GST invoice metadata and downloadable PDF generation")
public class InvoiceController {

    private final InvoiceServices InvoiceServices;

    /**
     * Retrieves structured GST invoice metadata for an order.
     *
     * @param orderId order identifier
     * @return wrapped InvoiceDto
     */
    @GetMapping("/{orderId}")
    @Operation(summary = "Get GST invoice metadata for an order")
    public ResponseEntity<ApiResponseDto<InvoiceDto>> getInvoiceByOrderId(@PathVariable Long orderId) {
        ApiResponseDto<InvoiceDto> response = InvoiceServices.getInvoiceSummary(orderId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Generates and streams a downloadable GST Tax Invoice PDF for an order.
     *
     * @param orderId order identifier
     * @return PDF binary response with attachment disposition header
     */
    @GetMapping(value = "/{orderId}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Download GST PDF invoice")
    public ResponseEntity<byte[]> downloadInvoicePdf(@PathVariable Long orderId) {
        InvoiceServices.GeneratedInvoicePdf generated = InvoiceServices.generateInvoicePdf(orderId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(
                ContentDisposition.attachment()
                        .filename("invoice-" + generated.orderNumber() + ".pdf")
                        .build());
        return ResponseEntity.ok().headers(headers).body(generated.content());
    }
}
