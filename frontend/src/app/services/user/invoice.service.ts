import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import type { InvoiceDto } from '../../dto/shared';
import { ApiClientService } from '../shared/api-client.service';

/**
 * Retrieves GST invoice metadata and streams downloadable PDF invoices.
 */
@Injectable({ providedIn: 'root' })
export class InvoiceService {
  private readonly api = inject(ApiClientService);

  /**
   * Retrieves structured GST invoice metadata for a confirmed order.
   *
   * @param orderId - Order identifier
   * @returns Observable emitting the invoice metadata DTO
   */
  getInvoiceByOrderId(orderId: number): Observable<InvoiceDto> {
    return this.api.get<InvoiceDto>(`/invoices/${orderId}`);
  }

  /**
   * Downloads the GST-compliant PDF invoice binary stream for an order.
   *
   * @param orderId - Order identifier
   * @returns Observable emitting the PDF Blob
   */
  downloadInvoicePdf(orderId: number): Observable<Blob> {
    return this.api.getBlob(`/invoices/${orderId}/pdf`);
  }
}
