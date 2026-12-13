import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { IconComponent } from '../../shared/icon/icon.component';
import type { OrderDto, OrderStatus, OrderSummaryDto, ReturnRequestDto, ReturnType } from '../../../dto/shared';
import type { PageMetadata } from '../../../dto/shared/page.dto';
import { ToastService } from '../../../services/shared/toast.service';
import { InvoiceService } from '../../../services/user/invoice.service';
import { OrderService } from '../../../services/user/order.service';
import { OrderTimelineComponent } from './order-timeline.component';

/**
 * Customer order history, persisted status timeline, cancellation, and GST PDF invoice download view.
 */
@Component({
  selector: 'app-orders',
  standalone: true,
  imports: [RouterLink, CurrencyPipe, DatePipe, FormsModule, IconComponent, OrderTimelineComponent],
  templateUrl: './orders.component.html',
  styleUrl: './orders.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class OrdersComponent implements OnInit {
  private readonly orderService = inject(OrderService);
  private readonly invoiceService = inject(InvoiceService);
  private readonly toastService = inject(ToastService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly orders = signal<readonly OrderSummaryDto[]>([]);
  protected readonly selectedOrder = signal<OrderDto | null>(null);
  protected readonly selectedOrderId = signal<number | null>(null);
  protected readonly loading = signal<boolean>(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly detailLoading = signal<boolean>(false);
  protected readonly detailError = signal<string | null>(null);
  protected readonly orderNotFound = signal(false);
  protected readonly actionError = signal<string | null>(null);
  protected readonly cancelingOrderId = signal<number | null>(null);
  protected readonly downloadingPdf = signal<boolean>(false);
  protected readonly pageInfo = signal<PageMetadata | null>(null);
  protected readonly page = signal(0);
  protected readonly myReturns = signal<readonly ReturnRequestDto[]>([]);
  protected readonly showReturnForm = signal(false);
  protected readonly returnSubmitting = signal(false);
  protected returnType: ReturnType = 'REFUND';
  protected returnReason = '';
  protected returnQuantities: Record<number, number> = {};

  /**
   * Loads the user's orders and optionally opens a highlighted order from checkout.
   */
  ngOnInit(): void {
    this.route.paramMap.subscribe((params) => {
      const value = params.get('orderId');
      if (value === null) {
        this.orderNotFound.set(false);
        return;
      }
      const id = Number(value);
      if (!/^\d+$/.test(value) || !Number.isSafeInteger(id) || id <= 0) {
        this.orderNotFound.set(true);
        return;
      }
      if (this.selectedOrderId() !== id) this.viewOrder(id);
    });
    this.loadOrders();
    this.loadMyReturns();
    this.route.queryParamMap.subscribe((params) => {
      const highlightId = Number(params.get('highlightOrderId'));
      if (Number.isFinite(highlightId) && highlightId > 0) {
        this.viewOrder(highlightId);
      }
    });
  }

  /**
   * Loads full order details and status timeline for the selected order.
   *
   * @param orderId - Order identifier
   */
  protected viewOrder(orderId: number): void {
    this.orderNotFound.set(false);
    this.selectedOrderId.set(orderId);
    this.selectedOrder.set(null);
    this.detailError.set(null);
    this.detailLoading.set(true);
    this.orderService.getOrderById(orderId).subscribe({
      next: (order) => {
        if (this.selectedOrderId() !== orderId) return;
        this.selectedOrder.set(order);
        this.detailLoading.set(false);
      },
      error: (err: Error & { status?: number }) => {
        if (this.selectedOrderId() !== orderId) return;
        this.detailLoading.set(false);
        if (err.status === 404) {
          this.orderNotFound.set(true);
          return;
        }
        this.detailError.set(err.message || 'We could not load this order.');
      }
    });
  }

  protected selectOrder(orderId: number): void {
    this.viewOrder(orderId);
    void this.router.navigate(['/orders', orderId]);
  }

  protected selectedPaymentStatus(orderId: number): OrderSummaryDto['paymentStatus'] {
    return this.orders().find((order) => order.id === orderId)?.paymentStatus;
  }

  protected retrySelectedOrder(): void {
    const selectedId = this.selectedOrderId();
    if (selectedId !== null) this.viewOrder(selectedId);
  }

  protected changePage(page: number): void {
    const metadata = this.pageInfo();
    if (metadata && page >= 0 && page < metadata.totalPages) this.loadOrders(page);
  }

  /**
   * Cancels an eligible order and refreshes both the order list and active detail view.
   *
   * @param orderId - Order identifier
   */
  protected cancelOrder(orderId: number): void {
    this.cancelingOrderId.set(orderId);
    this.actionError.set(null);
    this.orderService.cancelOrder(orderId).subscribe({
      next: (updated) => {
        this.cancelingOrderId.set(null);
        this.selectedOrder.set(updated);
        this.loadOrders();
        this.toastService.showInfo('Order cancelled and stock restored.');
      },
      error: (err: Error) => {
        this.cancelingOrderId.set(null);
        this.actionError.set(err.message || 'We could not cancel this order. Refresh the order and try again.');
      }
    });
  }

  /**
   * Downloads the GST-compliant PDF invoice for the specified order.
   *
   * @param order - Order details for filename generation
   */
  protected downloadInvoice(order: OrderDto): void {
    this.actionError.set(null);
    this.downloadingPdf.set(true);
    this.invoiceService.downloadInvoicePdf(order.id).subscribe({
      next: (blob) => {
        this.downloadingPdf.set(false);
        const url = URL.createObjectURL(blob);
        const anchor = document.createElement('a');
        anchor.href = url;
        anchor.download = `invoice-${order.orderNumber}.pdf`;
        anchor.click();
        URL.revokeObjectURL(url);
      },
      error: (err: Error) => {
        this.downloadingPdf.set(false);
        this.actionError.set(err.message || 'We could not generate this invoice. Try again.');
      }
    });
  }

  /**
   * Returns whether an order is eligible for customer cancellation.
   *
   * @param status - Current order status
   * @returns True if the order can still be cancelled
   */
  protected canCancel(status: OrderStatus): boolean {
    return status === 'PLACED' || status === 'PAYMENT_PENDING'
      || status === 'PAID' || status === 'CONFIRMED';
  }

  /** Invoice snapshots are issued only after settlement or immediate COD confirmation. */
  protected canDownloadInvoice(status: OrderStatus): boolean {
    return status === 'PAID' || status === 'CONFIRMED'
      || status === 'SHIPPED' || status === 'DELIVERED';
  }

  protected loadOrders(page = this.page()): void {
    this.loadError.set(null);
    this.loading.set(true);
    this.orderService.listMyOrders(page, 20).subscribe({
      next: (page) => {
        this.orders.set(page.content);
        this.pageInfo.set(page.pagination);
        this.page.set(page.pagination.page);
        this.loading.set(false);
        if (this.selectedOrderId() === null && !this.orderNotFound() && page.content.length > 0) {
          this.viewOrder(page.content[0].id);
        }
      },
      error: (err: Error) => {
        this.loading.set(false);
        this.loadError.set(err.message || 'We could not load your orders. Check your connection and try again.');
      }
    });
  }

  /** Opens the return/exchange request form prefilled with item quantities. */
  protected openReturnForm(order: OrderDto): void {
    this.actionError.set(null);
    this.returnType = 'REFUND';
    this.returnReason = '';
    const nextQty: Record<number, number> = {};
    for (const item of order.items) {
      nextQty[item.id] = item.quantity;
    }
    this.returnQuantities = nextQty;
    this.showReturnForm.set(true);
  }

  /** Submits a customer return or exchange request for the selected order. */
  protected submitReturn(order: OrderDto): void {
    this.actionError.set(null);
    const items = order.items
      .map((item) => ({ orderItemId: item.id, quantity: Number(this.returnQuantities[item.id] ?? 0) }))
      .filter((entry) => entry.quantity > 0);
    if (items.length === 0) {
      this.actionError.set('Select at least one item quantity to return.');
      return;
    }
    if (this.returnReason.trim().length < 5) {
      this.actionError.set('Please enter a return reason (at least 5 characters).');
      return;
    }

    this.returnSubmitting.set(true);
    this.orderService.createReturnRequest(order.id, {
      returnType: this.returnType,
      reason: this.returnReason.trim(),
      items
    }).subscribe({
      next: () => {
        this.returnSubmitting.set(false);
        this.showReturnForm.set(false);
        this.loadMyReturns();
        this.toastService.showSuccess('Return request submitted.');
      },
      error: (err: Error) => {
        this.returnSubmitting.set(false);
        this.actionError.set(err.message || 'Could not submit return request.');
      }
    });
  }

  /** Cancels a pending return request. */
  protected cancelMyReturn(returnId: number): void {
    this.orderService.cancelReturn(returnId).subscribe({
      next: () => {
        this.loadMyReturns();
        this.toastService.showInfo('Return request cancelled.');
      },
      error: (err: Error) => this.actionError.set(err.message)
    });
  }

  /** Returns customer return requests matching the specified order ID. */
  protected returnsForOrder(orderId: number): readonly ReturnRequestDto[] {
    return this.myReturns().filter((r) => r.orderId === orderId);
  }

  private loadMyReturns(): void {
    this.orderService.listMyReturns(0, 50).subscribe({
      next: (page) => this.myReturns.set(page.content),
      error: () => undefined
    });
  }
}
