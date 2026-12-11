import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AdminService } from './admin.service';

describe('AdminService catalog contract', () => {
  let service: AdminService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [AdminService, provideHttpClient(), provideHttpClientTesting()]
    });
    service = TestBed.inject(AdminService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lists archived products through the dedicated admin endpoint', () => {
    service.listProducts(false, 0, 100).subscribe();

    const request = http.expectOne((candidate) => candidate.url === '/api/v1/admin/products');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('active')).toBe('false');
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe('100');
    request.flush({ success: true, status: 200, message: 'products', timestamp: '', data: { content: [], totalElements: 0, totalPages: 0, number: 0, size: 100 } });
  });

  it('restores an archived product by setting the backend active flag', () => {
    service.updateProduct(33, { active: true }).subscribe();

    const request = http.expectOne('/api/v1/admin/products/33');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ active: true });
    request.flush({ success: true, status: 200, message: 'restored', timestamp: '', data: {} });
  });

  it('patches administrator-managed user roles on the contract route', () => {
    service.updateUserRole(19, { role: 'ADMIN' }).subscribe();

    const request = http.expectOne('/api/v1/admin/users/19/role');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ role: 'ADMIN' });
    request.flush({ success: true, status: 200, message: 'updated', timestamp: '', data: {} });
  });

  it('includes the required role when changing a user enabled flag', () => {
    service.updateUserRole(19, { role: 'CUSTOMER', enabled: false }).subscribe();

    const request = http.expectOne('/api/v1/admin/users/19/role');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ role: 'CUSTOMER', enabled: false });
    request.flush({ success: true, status: 200, message: 'updated', timestamp: '', data: {} });
  });

  it('requests orders with status and pagination filters', () => {
    service.listOrders('SHIPPED', 2, 25).subscribe();

    const request = http.expectOne((candidate) => candidate.url === '/api/v1/admin/orders');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('status')).toBe('SHIPPED');
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('25');
    request.flush({ success: true, status: 200, message: 'orders', timestamp: '', data: { content: [], totalElements: 0, totalPages: 0, number: 2, size: 25 } });
  });

  it('updates order fulfillment via PATCH and forwards the status note', () => {
    service.updateOrderStatus(71, { status: 'SHIPPED', note: 'Handed to carrier' }).subscribe();

    const request = http.expectOne('/api/v1/admin/orders/71/status');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ status: 'SHIPPED', note: 'Handed to carrier' });
    request.flush({ success: true, status: 200, message: 'updated', timestamp: '', data: {} });
  });

  it('records delivered COD collection through the administrator endpoint with an optional reference', () => {
    service.recordCodCollection(71, { reference: 'POD-71/2026' }).subscribe();

    const request = http.expectOne('/api/v1/admin/orders/71/cod-collection');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ reference: 'POD-71/2026' });
    request.flush({
      success: true,
      status: 201,
      message: 'collection recorded',
      timestamp: '',
      data: { orderId: 71, orderNumber: 'ORD-71', transactionId: 'TXN-71', reference: 'POD-71/2026' }
    });
  });

  it('lists users using bounded pagination parameters', () => {
    service.listUsers(0, 10).subscribe();

    const request = http.expectOne((candidate) => candidate.url === '/api/v1/admin/users');
    expect(request.request.params.get('page')).toBe('0');
    expect(request.request.params.get('size')).toBe('10');
    request.flush({ success: true, status: 200, message: 'users', timestamp: '', data: { content: [], totalElements: 0, totalPages: 0, number: 0, size: 10 } });
  });

  it('propagates forbidden responses without retrying or changing the request', () => {
    let message = '';
    service.listUsers().subscribe({ error: (error: Error) => message = error.message });

    const request = http.expectOne((candidate) => candidate.url === '/api/v1/admin/users');
    request.flush({ success: false, status: 403, message: 'Forbidden', timestamp: '', data: null }, { status: 403, statusText: 'Forbidden' });

    expect(message).toContain('Forbidden');
    http.expectNone((candidate) => candidate.url === '/api/v1/admin/users');
  });

  it('records a reason-coded inventory adjustment for a product', () => {
    service.adjustInventory(12, { reasonCode: 'RESTOCK', quantityDelta: 5, note: 'Batch 1' }).subscribe();

    const request = http.expectOne('/api/v1/admin/products/12/inventory-adjustments');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ reasonCode: 'RESTOCK', quantityDelta: 5, note: 'Batch 1' });
    request.flush({ success: true, status: 201, message: 'adjusted', timestamp: '', data: {} });
  });

  it('lists inventory adjustments with optional productId filter', () => {
    service.listInventoryAdjustments(12, 0, 20).subscribe();

    const request = http.expectOne((candidate) => candidate.url === '/api/v1/admin/inventory-adjustments');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('productId')).toBe('12');
    request.flush({ success: true, status: 200, message: 'fetched', timestamp: '', data: { content: [], totalElements: 0, totalPages: 0, number: 0, size: 20 } });
  });

  it('lists and moderates customer reviews through admin endpoints', () => {
    service.listAdminReviews(false, 0, 20).subscribe();
    const listReq = http.expectOne((candidate) => candidate.url === '/api/v1/admin/reviews');
    expect(listReq.request.method).toBe('GET');
    expect(listReq.request.params.get('hidden')).toBe('false');
    listReq.flush({ success: true, status: 200, message: 'fetched', timestamp: '', data: { content: [], totalElements: 0, totalPages: 0, number: 0, size: 20 } });

    service.moderateReview(44, { hidden: true, moderationReason: 'Spam' }).subscribe();
    const modReq = http.expectOne('/api/v1/admin/reviews/44/moderation');
    expect(modReq.request.method).toBe('PATCH');
    expect(modReq.request.body).toEqual({ hidden: true, moderationReason: 'Spam' });
    modReq.flush({ success: true, status: 200, message: 'moderated', timestamp: '', data: {} });
  });

  it('lists, replies to, and updates support tickets through admin endpoints', () => {
    service.listAdminTickets('OPEN', 'HIGH', 0, 20).subscribe();
    const listReq = http.expectOne((candidate) => candidate.url === '/api/v1/admin/tickets');
    expect(listReq.request.method).toBe('GET');
    expect(listReq.request.params.get('status')).toBe('OPEN');
    expect(listReq.request.params.get('priority')).toBe('HIGH');
    listReq.flush({ success: true, status: 200, message: 'fetched', timestamp: '', data: { content: [], totalElements: 0, totalPages: 0, number: 0, size: 20 } });

    service.replyAsAdmin(88, { message: 'Investigating now' }).subscribe();
    const replyReq = http.expectOne('/api/v1/admin/tickets/88/messages');
    expect(replyReq.request.method).toBe('POST');
    expect(replyReq.request.body).toEqual({ message: 'Investigating now' });
    replyReq.flush({ success: true, status: 201, message: 'replied', timestamp: '', data: {} });

    service.updateTicketAsAdmin(88, { status: 'RESOLVED', resolutionNote: 'Done' }).subscribe();
    const patchReq = http.expectOne('/api/v1/admin/tickets/88');
    expect(patchReq.request.method).toBe('PATCH');
    expect(patchReq.request.body).toEqual({ status: 'RESOLVED', resolutionNote: 'Done' });
    patchReq.flush({ success: true, status: 200, message: 'updated', timestamp: '', data: {} });
  });
});
