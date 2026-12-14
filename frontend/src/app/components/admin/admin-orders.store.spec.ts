import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { AdminService } from '../../services/admin/admin.service';
import { ToastService } from '../../services/shared/toast.service';
import { AdminOrdersStore } from './admin-orders.store';

describe('AdminOrdersStore', () => {
  it('preserves shipment drafts on failure and clears them after a successful update', () => {
    const api = jasmine.createSpyObj<AdminService>('AdminService', ['updateOrderStatus']);
    const toast = jasmine.createSpyObj<ToastService>('ToastService', ['showError', 'showSuccess']);
    TestBed.configureTestingModule({ providers: [
      AdminOrdersStore, { provide: AdminService, useValue: api }, { provide: ToastService, useValue: toast },
    ] });
    const store = TestBed.inject(AdminOrdersStore);
    const refresh = jasmine.createSpy('refresh');
    store.setShipmentDraftField(7, 'trackingNumber', ' SYN-7 ');
    api.updateOrderStatus.and.returnValue(throwError(() => new Error('Unavailable')));
    store.updateStatus(7, 'SHIPPED', refresh);
    expect(store.shipmentDraft(7).trackingNumber).toBe(' SYN-7 ');
    expect(refresh).not.toHaveBeenCalled();
    api.updateOrderStatus.and.returnValue(of({} as import('../../dto/shared').OrderDto));
    store.updateStatus(7, 'SHIPPED', refresh);
    expect(api.updateOrderStatus).toHaveBeenCalledWith(7, { status: 'SHIPPED', trackingNumber: 'SYN-7' });
    expect(store.shipmentDraft(7).trackingNumber).toBe('');
    expect(refresh).toHaveBeenCalledTimes(1);
  });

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
