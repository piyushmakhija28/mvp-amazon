package com.amazon.mvp.service;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.InvoiceDto;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service contract generating GST tax invoice metadata and OpenPDF binary documents for paid or confirmed orders.
 */
public interface InvoiceServices {

    /**
     * Retrieves structured GST invoice metadata for an eligible order.
     *
     * @param orderId order identifier
     * @return API response containing InvoiceDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<InvoiceDto> getInvoiceSummary(Long orderId);

    /**
     * Generates a downloadable GST Tax Invoice PDF byte array using OpenPDF.
     *
     * @param orderId order identifier
     * @return generated PDF document bytes and order number metadata
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    GeneratedInvoicePdf generateInvoicePdf(Long orderId);

    /**
     * Value record holding generated invoice PDF bytes and the associated order number.
     *
     * @param orderNumber human-readable order number
     * @param content     PDF binary payload
     */
    record GeneratedInvoicePdf(String orderNumber, byte[] content) {
    }
}
