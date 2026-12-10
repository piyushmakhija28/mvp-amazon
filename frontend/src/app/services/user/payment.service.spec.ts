import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { PaymentService } from './payment.service';
import type { PaymentDto } from '../../dto/shared';

describe('PaymentService', () => {
  let service: PaymentService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [PaymentService, provideHttpClient(), provideHttpClientTesting()]
    });
    service = TestBed.inject(PaymentService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sends the exact Razorpay callback fields to the server verification endpoint', () => {
    const callback = {
      razorpayPaymentId: 'pay_123abc',
      razorpayOrderId: 'order_456def',
      razorpaySignature: 'a'.repeat(64)
    };
    let result: PaymentDto | undefined;

    service.verifyRazorpayPayment(callback).subscribe((payment) => result = payment);

    const request = http.expectOne('/api/v1/payments/verify/razorpay');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(callback);
    expect(request.request.body.amount).toBeUndefined();
    const verified: PaymentDto = {
      transactionId: 'TXN-123',
      orderId: 12,
      paymentMethod: 'CARD',
      status: 'SUCCEEDED',
      amount: 1499.5,
      currency: 'INR',
      requiresOtp: false
    };
    request.flush({ success: true, status: 200, message: 'verified', timestamp: '', data: verified });

    expect(result).toEqual(verified);
  });

  it('preserves the backend NET_BANKING enum in the initiate request', () => {
    service.initiatePayment({
      orderId: 7,
      paymentMethod: 'NET_BANKING',
      idempotencyKey: 'pay-7-1',
      bankCode: 'HDFC'
    }).subscribe();

    const request = http.expectOne('/api/v1/payments/initiate');
    expect(request.request.body.paymentMethod).toBe('NET_BANKING');
    request.flush({ success: true, status: 201, message: 'initiated', timestamp: '', data: {} });
  });

  it('sends COD initiation without instrument or client amount fields', () => {
    service.initiatePayment({ orderId: 28, paymentMethod: 'COD', idempotencyKey: 'cod-28-1' }).subscribe();

    const request = http.expectOne('/api/v1/payments/initiate');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ orderId: 28, paymentMethod: 'COD', idempotencyKey: 'cod-28-1' });
    expect(request.request.body.amount).toBeUndefined();
    request.flush({ success: true, status: 201, message: 'created', timestamp: '', data: {} });
  });

  it('sends simulated decline through the confirmation contract', () => {
    service.confirmPayment({ transactionId: 'TXN-28', simulatedOutcome: 'FAILED' }).subscribe();

    const request = http.expectOne('/api/v1/payments/confirm');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ transactionId: 'TXN-28', simulatedOutcome: 'FAILED' });
    request.flush({ success: true, status: 200, message: 'failed', timestamp: '', data: { transactionId: 'TXN-28', orderId: 28, paymentMethod: 'UPI', status: 'FAILED', amount: 100, currency: 'INR', requiresOtp: false } });
  });

  it('looks up provider checkout status after browser completion is ambiguous', () => {
    service.getPaymentStatus('TXN-28').subscribe();

    const request = http.expectOne('/api/v1/payments/TXN-28');
    expect(request.request.method).toBe('GET');
    request.flush({ success: true, status: 200, message: 'reconciled', timestamp: '', data: {} });
  });

  it('surfaces server-side Razorpay verification failures to the caller', () => {
    let message = '';
    service.verifyRazorpayPayment({
      razorpayPaymentId: 'pay_bad',
      razorpayOrderId: 'order_bad',
      razorpaySignature: 'bad-signature'
    }).subscribe({ error: (error: Error) => message = error.message });

    const request = http.expectOne('/api/v1/payments/verify/razorpay');
    request.flush({ success: false, status: 400, message: 'Invalid signature', timestamp: '', data: null }, { status: 400, statusText: 'Bad Request' });

    expect(message).toContain('Invalid signature');
  });
});
