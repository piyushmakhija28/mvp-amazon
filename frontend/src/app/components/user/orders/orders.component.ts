import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import type { OrderDto, OrderStatus, OrderSummaryDto } from '../../../dto/shared';
import type { PageMetadata } from '../../../dto/shared/page.dto';
import { ToastService } from '../../../services/shared/toast.service';
import { InvoiceService } from '../../../services/user/invoice.service';
import { OrderService } from '../../../services/user/order.service';

/**
 * Customer order history, persisted status timeline, cancellation, and GST PDF invoice download view.
 */
@Component({
  selector: 'app-orders',
  standalone: true,
  imports: [RouterLink, CurrencyPipe, DatePipe],
  templateUrl: './orders.component.html',
  styleUrl: './orders.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class OrdersComponent implements OnInit {
  private readonly orderService = inject(OrderService);
  private readonly invoiceService = inject(InvoiceService);
  private readonly toastService = inject(ToastService);
  private readonly route = inject(ActivatedRoute);

  protected readonly orders = signal<readonly OrderSummaryDto[]>([]);
  protected readonly selectedOrder = signal<OrderDto | null>(null);
  protected readonly selectedOrderId = signal<number | null>(null);
  protected readonly loading = signal<boolean>(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly detailLoading = signal<boolean>(false);
  protected readonly detailError = signal<string | null>(null);
  protected readonly actionError = signal<string | null>(null);
  protected readonly cancelingOrderId = signal<number | null>(null);
  protected readonly downloadingPdf = signal<boolean>(false);
  protected readonly pageInfo = signal<PageMetadata | null>(null);
  protected readonly page = signal(0);

  /**
   * Loads the user's orders and optionally opens a highlighted order from checkout.
   */
  ngOnInit(): void {
    this.loadOrders();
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
    this.selectedOrderId.set(orderId);
    this.selectedOrder.set(null);
    this.detailError.set(null);
    this.detailLoading.set(true);
    this.orderService.getOrderById(orderId).subscribe({
      next: (order) => {
        this.selectedOrder.set(order);
        this.detailLoading.set(false);
      },
      error: (err: Error) => {
        this.detailLoading.set(false);
        this.detailError.set(err.message || 'We could not load this order.');
      }
    });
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
        if (this.selectedOrderId() === null && page.content.length > 0) {
          this.viewOrder(page.content[0].id);
        }
      },
      error: (err: Error) => {
        this.loading.set(false);
        this.loadError.set(err.message || 'We could not load your orders. Check your connection and try again.');
      }
    });
  }
}
