import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import type { CartDto } from '../../dto/shared';
import { CartService } from './cart.service';

describe('CartService load state', () => {
  let service: CartService;
  let http: HttpTestingController;

  const emptyCart: CartDto = {
    id: 14,
    items: [],
    totalItems: 0,
    subtotal: 0,
    estimatedGst: 0,
    deliveryFee: 0,
    grandTotal: 0
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [CartService, provideHttpClient(), provideHttpClientTesting()]
    });
    service = TestBed.inject(CartService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('shares the in-flight request and treats an empty response as loaded, not as initial state', () => {
    let firstResult: CartDto | undefined;
    let secondResult: CartDto | undefined;
    service.loadCart().subscribe((cart) => firstResult = cart);
    service.loadCart().subscribe((cart) => secondResult = cart);

    expect(service.cartLoading()).toBeTrue();
    expect(service.cartLoadError()).toBeFalse();
    const request = http.expectOne('/api/v1/cart');
    request.flush({ success: true, status: 200, message: 'ok', timestamp: '', data: emptyCart });

    expect(firstResult).toEqual(emptyCart);
    expect(secondResult).toEqual(emptyCart);
    expect(service.cart()).toEqual(emptyCart);
    expect(service.cartLoading()).toBeFalse();
    expect(service.cartLoadError()).toBeFalse();
  });

  it('exposes load failure and clears it after a successful retry', () => {
    service.loadCart().subscribe({ error: () => undefined });
    http.expectOne('/api/v1/cart').flush(
      { success: false, status: 503, message: 'Unavailable', timestamp: '', data: null },
      { status: 503, statusText: 'Service Unavailable' }
    );

    expect(service.cart()).toBeNull();
    expect(service.cartLoading()).toBeFalse();
    expect(service.cartLoadError()).toBeTrue();

    service.loadCart().subscribe();
    expect(service.cartLoading()).toBeTrue();
    expect(service.cartLoadError()).toBeFalse();
    http.expectOne('/api/v1/cart').flush({
      success: true,
      status: 200,
      message: 'ok',
      timestamp: '',
      data: emptyCart
    });

    expect(service.cart()).toEqual(emptyCart);
    expect(service.cartLoading()).toBeFalse();
    expect(service.cartLoadError()).toBeFalse();
  });
});
