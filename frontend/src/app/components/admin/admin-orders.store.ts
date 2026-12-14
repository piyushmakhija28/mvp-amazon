import { Injectable, inject, signal } from '@angular/core';
import type { OrderStatus, OrderSummaryDto } from '../../dto/shared';
import { AdminService } from '../../services/admin/admin.service';
import { ToastService } from '../../services/shared/toast.service';

@Injectable()
export class AdminOrdersStore {
  private readonly api = inject(AdminService);
  private readonly toast = inject(ToastService);
  readonly orders = signal<readonly OrderSummaryDto[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly page = signal(0);
  readonly totalElements = signal(0);
  readonly totalPages = signal(0);
  readonly codCollectionReferences = signal<Readonly<Record<number, string>>>({});
  readonly shipmentDrafts = signal<Readonly<Record<number, {
    readonly shippingCarrier: string; readonly trackingNumber: string; readonly trackingUrl: string;
  }>>>({});

  shipmentDraft(orderId: number): { readonly shippingCarrier: string; readonly trackingNumber: string; readonly trackingUrl: string } {
    return this.shipmentDrafts()[orderId] ?? { shippingCarrier: '', trackingNumber: '', trackingUrl: '' };
  }

  setShipmentDraftField(orderId: number, field: 'shippingCarrier' | 'trackingNumber' | 'trackingUrl', value: string): void {
    this.shipmentDrafts.update(current => ({ ...current, [orderId]: { ...this.shipmentDraft(orderId), [field]: value } }));
  }

  updateStatus(orderId: number, status: OrderStatus, onUpdated: () => void): void {
    const draft = this.shipmentDraft(orderId);
    const payload = status === 'SHIPPED' ? {
      status,
      ...(draft.shippingCarrier.trim() ? { shippingCarrier: draft.shippingCarrier.trim() } : {}),
      ...(draft.trackingNumber.trim() ? { trackingNumber: draft.trackingNumber.trim() } : {}),
      ...(draft.trackingUrl.trim() ? { trackingUrl: draft.trackingUrl.trim() } : {}),
    } : { status };
    this.api.updateOrderStatus(orderId, payload).subscribe({
      next: () => {
        if (status === 'SHIPPED') this.shipmentDrafts.update(current => {
          const next = { ...current }; delete next[orderId]; return next;
        });
        onUpdated();
        this.toast.showSuccess(`Order status updated to ${status}.`);
      },
      error: (err: Error) => this.toast.showError(err.message),
    });
  }

  recordCodCollection(orderId: number, onUpdated: () => void): void {
    const reference = (this.codCollectionReferences()[orderId] ?? '').trim();
    this.api.recordCodCollection(orderId, reference ? { reference } : {}).subscribe({
      next: collection => {
        this.codCollectionReferences.update(current => {
          const next = { ...current }; delete next[orderId]; return next;
        });
        onUpdated();
        this.toast.showSuccess(
          `COD collection recorded for ${collection.orderNumber}${collection.reference ? ` (${collection.reference})` : ''}.`,
        );
      },
      error: (err: Error) => this.toast.showError(err.message),
    });
  }

  load(status: OrderStatus | '', pageSize: number): void {
    this.loading.set(true);
    this.error.set(null);
    this.api.listOrders(status === '' ? undefined : status, this.page(), pageSize).subscribe({
      next: (page) => {
        this.orders.set(page.content);
        this.page.set(page.pagination.page);
        this.totalElements.set(page.pagination.totalElements);
        this.totalPages.set(page.pagination.totalPages);
        this.loading.set(false);
      },
      error: (err: Error) => {
        this.error.set(err.message || 'Orders could not be loaded.');
        this.loading.set(false);
        this.toast.showError(err.message);
      },
    });
  }
}
