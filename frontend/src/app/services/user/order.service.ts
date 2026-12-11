import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import type {
  OrderDto,
  OrderNotificationDto,
  OrderQuoteDto,
  OrderSummaryDto,
  PageDto,
  ReturnRequestDto
} from '../../dto/shared';
import type { OrderQuoteForm } from '../../forms/admin/category-coupon.form';
import type { OrderCreateForm } from '../../forms/user/order.form';
import type { ReturnRequestCreateForm } from '../../forms/user/return.form';
import { ApiClientService } from '../shared/api-client.service';

/**
 * Manages customer order creation, history retrieval, details, and cancellation.
 */
@Injectable({ providedIn: 'root' })
export class OrderService {
  private readonly api = inject(ApiClientService);

  /**
   * Retrieves paginated order summaries for the authenticated user.
   *
   * @param page - Zero-based page index
   * @param size - Page size
   * @returns Observable emitting paginated order summaries
   */
  listMyOrders(page = 0, size = 10): Observable<PageDto<OrderSummaryDto>> {
    return this.api.get<PageDto<OrderSummaryDto>>('/orders', { page, size });
  }

  /**
   * Creates an order from the authenticated user's current shopping cart.
   *
   * @param form - Selected shipping address and optional delivery notes
   * @returns Observable emitting the created order DTO
   */
  createOrder(form: OrderCreateForm): Observable<OrderDto> {
    return this.api.post<OrderDto, OrderCreateForm>('/orders', form);
  }

  /**
   * Retrieves full order details, line items, and status timeline.
   *
   * @param orderId - Order identifier
   * @returns Observable emitting the full order DTO
   */
  getOrderById(orderId: number): Observable<OrderDto> {
    return this.api.get<OrderDto>(`/orders/${orderId}`);
  }

  /**
   * Cancels an eligible order and restores product inventory.
   *
   * @param orderId - Order identifier
   * @returns Observable emitting the updated order DTO
   */
  cancelOrder(orderId: number): Observable<OrderDto> {
    return this.api.post<OrderDto, Record<string, never>>(`/orders/${orderId}/cancel`, {});
  }

  /**
   * Lists paginated transactional order and shipment notifications for the signed-in customer.
   *
   * @param page - Zero-based page index
   * @param size - Page size
   * @returns Observable emitting paginated order notifications
   */
  listMyNotifications(page = 0, size = 20): Observable<PageDto<OrderNotificationDto>> {
    return this.api.get<PageDto<OrderNotificationDto>>('/users/me/notifications', { page, size });
  }

  /** Computes a server-authoritative checkout quote with optional coupon discount. */
  quoteOrder(form: OrderQuoteForm): Observable<OrderQuoteDto> {
    return this.api.post<OrderQuoteDto, OrderQuoteForm>('/orders/quote', form);
  }

  /** Submits a return or exchange request for a delivered order. */
  createReturnRequest(orderId: number, form: ReturnRequestCreateForm): Observable<ReturnRequestDto> {
    return this.api.post<ReturnRequestDto, ReturnRequestCreateForm>(`/orders/${orderId}/returns`, form);
  }

  /** Lists paginated return requests owned by the signed-in customer. */
  listMyReturns(page = 0, size = 20): Observable<PageDto<ReturnRequestDto>> {
    return this.api.get<PageDto<ReturnRequestDto>>('/returns', { page, size });
  }

  /** Cancels a pending customer return request. */
  cancelReturn(returnId: number): Observable<ReturnRequestDto> {
    return this.api.post<ReturnRequestDto, Record<string, never>>(`/returns/${returnId}/cancel`, {});
  }
}
