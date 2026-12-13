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
