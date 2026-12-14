import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { AdminService } from '../../services/admin/admin.service';
import { ToastService } from '../../services/shared/toast.service';
import { AdminProductsStore } from './admin-products.store';
import type { ProductDto } from '../../dto/shared';

describe('AdminProductsStore', () => {
  it('refreshes after a successful product update and reports failure', () => {
    const api = jasmine.createSpyObj<AdminService>('AdminService', ['updateProduct']);
    const toast = jasmine.createSpyObj<ToastService>('ToastService', ['showError', 'showSuccess']);
    api.updateProduct.and.returnValue(of({} as ProductDto));
    TestBed.configureTestingModule({ providers: [
      AdminProductsStore, { provide: AdminService, useValue: api }, { provide: ToastService, useValue: toast },
    ] });
    const store = TestBed.inject(AdminProductsStore);
    const refresh = jasmine.createSpy('refresh');
    store.update(7, { title: 'Synthetic' }, refresh);
    expect(refresh).toHaveBeenCalledTimes(1);
    api.updateProduct.and.returnValue(throwError(() => new Error('Unavailable')));
    store.update(7, { title: 'Synthetic' }, refresh);
    expect(refresh).toHaveBeenCalledTimes(1);
    expect(toast.showError).toHaveBeenCalledWith('Unavailable');
  });

  it('loads a filtered page and reports a failed reload', () => {
    const api = jasmine.createSpyObj<AdminService>('AdminService', ['listProducts']);
    const toast = jasmine.createSpyObj<ToastService>('ToastService', ['showError']);
    api.listProducts.and.returnValue(of({
      content: [], pagination: { page: 2, size: 50, totalElements: 101, totalPages: 3, last: true },
    }));
    TestBed.configureTestingModule({ providers: [
      AdminProductsStore, { provide: AdminService, useValue: api }, { provide: ToastService, useValue: toast },
    ] });
    const store = TestBed.inject(AdminProductsStore);
    store.page.set(2);
    store.load('archived', 50);
    expect(api.listProducts).toHaveBeenCalledWith(false, 2, 50);
    expect(store.totalPages()).toBe(3);
    api.listProducts.and.returnValue(throwError(() => new Error('Unavailable')));
    store.load('all', 50);
    expect(store.error()).toBe('Unavailable');
    expect(store.loading()).toBeFalse();
  });
});
