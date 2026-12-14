import { Injectable, inject, signal } from '@angular/core';
import type { ProductDto } from '../../dto/shared';
import type { ProductCreateForm, ProductUpdateForm } from '../../forms/admin/product.form';
import { AdminService } from '../../services/admin/admin.service';
import { ToastService } from '../../services/shared/toast.service';

@Injectable()
export class AdminProductsStore {
  private readonly api = inject(AdminService);
  private readonly toast = inject(ToastService);
  readonly products = signal<readonly ProductDto[]>([]);
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  readonly page = signal(0);
  readonly totalElements = signal(0);
  readonly totalPages = signal(0);

  create(payload: ProductCreateForm, onSaved: () => void): void {
    this.api.createProduct(payload).subscribe({
      next: () => { onSaved(); this.toast.showSuccess('Product created.'); },
      error: (err: Error) => this.toast.showError(err.message),
    });
  }

  update(id: number, payload: ProductUpdateForm, onSaved: () => void): void {
    this.api.updateProduct(id, payload).subscribe({
      next: () => { onSaved(); this.toast.showSuccess('Product updated.'); },
      error: (err: Error) => this.toast.showError(err.message),
    });
  }

  archive(id: number, onSaved: () => void): void {
    this.api.deleteProduct(id).subscribe({
      next: () => { onSaved(); this.toast.showInfo('Product archived.'); },
      error: (err: Error) => this.toast.showError(err.message),
    });
  }

  setActive(id: number, active: boolean, onSaved: () => void): void {
    this.api.updateProduct(id, { active }).subscribe({
      next: () => { onSaved(); this.toast.showSuccess(active ? 'Product restored.' : 'Product archived.'); },
      error: (err: Error) => this.toast.showError(err.message),
    });
  }

  load(filter: 'all' | 'active' | 'archived', pageSize: number): void {
    const active = filter === 'all' ? undefined : filter === 'active';
    this.loading.set(true);
    this.error.set(null);
    this.api.listProducts(active, this.page(), pageSize).subscribe({
      next: (page) => {
        this.products.set(page.content);
        this.page.set(page.pagination.page);
        this.totalElements.set(page.pagination.totalElements);
        this.totalPages.set(page.pagination.totalPages);
        this.loading.set(false);
      },
      error: (err: Error) => {
        this.error.set(err.message || 'Products could not be loaded.');
        this.loading.set(false);
        this.toast.showError(err.message);
      },
    });
  }
}
