import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import type { OrderDto, OrderSummaryDto, PageDto } from '../../../dto/shared';
import { InvoiceService } from '../../../services/user/invoice.service';
import { OrderService } from '../../../services/user/order.service';
import { ToastService } from '../../../services/shared/toast.service';
import { OrdersComponent } from './orders.component';

describe('OrdersComponent customer history states', () => {
  const firstOrder: OrderSummaryDto = {
    id: 31,
    orderNumber: 'ORD-2026-00031',
    status: 'SHIPPED',
    itemCount: 1,
    grandTotal: 167,
    createdAt: '2026-12-10T09:00:00Z',
    paymentMethod: 'UPI',
    paymentStatus: 'SUCCEEDED'
  };
  const secondOrder: OrderSummaryDto = { ...firstOrder, id: 32, orderNumber: 'ORD-2026-00032', status: 'DELIVERED' };
  const detail = (id: number, orderNumber: string): OrderDto => ({
    id,
    orderNumber,
    status: 'SHIPPED',
    subtotal: 100,
    cgstAmount: 9,
    sgstAmount: 9,
    igstAmount: 0,
    shippingFee: 49,
    grandTotal: 167,
    shippingFullName: 'Alex Buyer',
    shippingPhone: '+919876543210',
    shippingLine1: '12 Market Road',
    shippingCity: 'Pune',
    shippingState: 'Maharashtra',
    shippingPostalCode: '411001',
    shippingCountry: 'India',
    items: [{ id: 81, productId: 10, productTitle: 'Notebook', sku: 'NOTE-10', quantity: 1, unitPrice: 100, gstAmount: 18, lineTotal: 118 }],
    timeline: [{ status: 'PLACED', changedAt: '2026-12-10T09:00:00Z' }],
    createdAt: '2026-12-10T09:00:00Z'
  });
  const page = (content: readonly OrderSummaryDto[], index: number, totalPages: number): PageDto<OrderSummaryDto> => ({
    content,
    pagination: { page: index, size: 20, totalElements: totalPages * 20, totalPages, last: index === totalPages - 1 }
  });
  const ordersApi = jasmine.createSpyObj<OrderService>('OrderService', ['listMyOrders', 'getOrderById', 'cancelOrder', 'listMyReturns', 'createReturnRequest', 'cancelReturn']);
  const invoiceApi = jasmine.createSpyObj<InvoiceService>('InvoiceService', ['downloadInvoicePdf']);
  const toast = jasmine.createSpyObj<ToastService>('ToastService', ['showSuccess', 'showInfo', 'showError']);

  beforeEach(async () => {
    ordersApi.listMyOrders.calls.reset();
    ordersApi.getOrderById.calls.reset();
    ordersApi.cancelOrder.calls.reset();
    ordersApi.listMyReturns.calls.reset();
    ordersApi.listMyReturns.and.returnValue(of({
      content: [],
      pagination: { page: 0, size: 50, totalElements: 0, totalPages: 0, first: true, last: true }
    }));
    invoiceApi.downloadInvoicePdf.calls.reset();
    toast.showInfo.calls.reset();
    toast.showError.calls.reset();
    ordersApi.listMyOrders.and.returnValue(of(page([firstOrder], 0, 1)));
    ordersApi.getOrderById.and.callFake((id: number) => of(detail(id, id === 31 ? firstOrder.orderNumber : secondOrder.orderNumber)));
    ordersApi.cancelOrder.and.returnValue(of(detail(31, firstOrder.orderNumber)));
    invoiceApi.downloadInvoicePdf.and.returnValue(of(new Blob(['invoice'])));
    await TestBed.configureTestingModule({
      imports: [OrdersComponent],
      providers: [
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { paramMap: of(convertToParamMap({})), queryParamMap: of(convertToParamMap({})) } },
        { provide: OrderService, useValue: ordersApi },
        { provide: InvoiceService, useValue: invoiceApi },
        { provide: ToastService, useValue: toast }
      ]
    }).compileComponents();
  });

  afterEach(() => TestBed.resetTestingModule());

  it('distinguishes an API failure from an empty order history and offers retry', () => {
    ordersApi.listMyOrders.and.returnValues(
      throwError(() => new Error('Orders temporarily unavailable')),
      of(page([], 0, 0))
    );
    const fixture = TestBed.createComponent(OrdersComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    expect(root.querySelector('[role="alert"]')?.textContent).toContain('Orders temporarily unavailable');
    expect(root.textContent).not.toContain('Your orders will show up here');
    (root.querySelector('.orders-state button') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(root.textContent).toContain('No orders yet');
    expect(root.textContent).toContain('Shop products');
    expect(ordersApi.listMyOrders.calls.count()).toBe(2);
  });

  it('loads details for the selected order and pages through the history', () => {
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    ordersApi.listMyOrders.and.callFake((index = 0) => of(index === 0
      ? page([firstOrder], 0, 2)
      : page([secondOrder], 1, 2)));
    const fixture = TestBed.createComponent(OrdersComponent);
    fixture.detectChanges();
    let root = fixture.nativeElement as HTMLElement;

    expect(root.textContent).toContain('ORD-2026-00031');
    expect(root.textContent).toContain('UPI');
    expect(root.textContent).toContain('SUCCEEDED');
    expect(root.textContent).toContain('12 Market Road');
    expect(root.textContent).toContain('GST and order total');

    (Array.from(root.querySelectorAll('button')).find((button) => button.textContent?.includes('Next')) as HTMLButtonElement).click();
    fixture.detectChanges();
    root = fixture.nativeElement as HTMLElement;

    expect(ordersApi.listMyOrders).toHaveBeenCalledWith(1, 20);
    expect(root.textContent).toContain('Page 2 of 2');
    expect(root.textContent).toContain('ORD-2026-00032');
    (Array.from(root.querySelectorAll('.order-summary-card')).find((button) => button.textContent?.includes('ORD-2026-00032')) as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(ordersApi.getOrderById).toHaveBeenCalledWith(32);
    expect(navigate).toHaveBeenCalledWith(['/orders', 32]);
    expect((fixture.nativeElement as HTMLElement).querySelector('#order-detail-title')?.textContent).toContain('ORD-2026-00032');
  });
});
