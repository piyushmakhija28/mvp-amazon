import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { AdminService } from '../../services/admin/admin.service';
import { ToastService } from '../../services/shared/toast.service';
import { AdminOrdersStore } from './admin-orders.store';

describe('AdminOrdersStore', () => {
  it('loads the requested status and reports a failed reload', () => {
    const api = jasmine.createSpyObj<AdminService>('AdminService', ['listOrders']);
    const toast = jasmine.createSpyObj<ToastService>('ToastService', ['showError']);
    api.listOrders.and.returnValue(of({
      content: [], pagination: { page: 1, size: 50, totalElements: 51, totalPages: 2, last: true },
    }));
    TestBed.configureTestingModule({ providers: [
      AdminOrdersStore, { provide: AdminService, useValue: api }, { provide: ToastService, useValue: toast },
    ] });
    const store = TestBed.inject(AdminOrdersStore);
    store.page.set(1);
    store.load('SHIPPED', 50);
    expect(api.listOrders).toHaveBeenCalledWith('SHIPPED', 1, 50);
    expect(store.totalPages()).toBe(2);
    api.listOrders.and.returnValue(throwError(() => new Error('Unavailable')));
    store.load('', 50);
    expect(store.error()).toBe('Unavailable');
    expect(store.loading()).toBeFalse();
  });
});
