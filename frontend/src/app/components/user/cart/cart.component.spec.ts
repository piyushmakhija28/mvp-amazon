import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import type { CartDto } from '../../../dto/shared';
import { CartComponent } from './cart.component';

describe('CartComponent loading and empty states', () => {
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

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CartComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('shows loading feedback until the server confirms the cart is empty', () => {
    const fixture = TestBed.createComponent(CartComponent);
    fixture.detectChanges();
    const cartRequest = http.expectOne('/api/v1/cart');
    http.expectOne('/api/v1/wishlist').flush({
      success: true,
      status: 200,
      message: 'ok',
      timestamp: '',
      data: []
    });

    let page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('[role="status"]')?.textContent).toContain('Loading your bag');
    expect(page.textContent).not.toContain('Your bag is empty');

    cartRequest.flush({ success: true, status: 200, message: 'ok', timestamp: '', data: emptyCart });
    fixture.detectChanges();
    page = fixture.nativeElement as HTMLElement;

    expect(page.querySelector('[role="status"]')).toBeNull();
    expect(page.querySelector('.empty-cart h2')?.textContent?.trim()).toBe('Your bag is empty');
    expect(page.querySelector('.empty-cart a')?.textContent?.trim()).toBe('Shop products');
    const summary = page.querySelector('.summary-panel')?.textContent?.replace(/\s+/g, '');
    expect(summary).toContain('Subtotal(0items)\u20b90.00');
    expect(summary).toContain('EstimatedGST\u20b90.00');
    expect(summary).toContain('DeliveryFREE');
    expect(summary).toContain('Total\u20b90.00');
    expect((page.querySelector('.summary-panel button') as HTMLButtonElement).disabled).toBeTrue();
  });

  it('shows the actual delivery fee for a non-empty cart below the free-shipping threshold', () => {
    const fixture = TestBed.createComponent(CartComponent);
    fixture.detectChanges();
    http.expectOne('/api/v1/wishlist').flush({
      success: true,
      status: 200,
      message: 'ok',
      timestamp: '',
      data: []
    });
    const cartWithDeliveryFee: CartDto = {
      ...emptyCart,
      items: [{
        id: 31,
        productId: 9,
        title: 'Everyday notebook',
        unitPrice: 100,
        quantity: 1,
        lineTotal: 100,
        availableStockQuantity: 12,
        inStock: true
      }],
      totalItems: 1,
      subtotal: 100,
      estimatedGst: 18,
      deliveryFee: 49,
      grandTotal: 167
    };
    http.expectOne('/api/v1/cart').flush({
      success: true,
      status: 200,
      message: 'ok',
      timestamp: '',
      data: cartWithDeliveryFee
    });
    fixture.detectChanges();

    const page = fixture.nativeElement as HTMLElement;
    const summary = page.querySelector('.summary-panel')?.textContent?.replace(/\s+/g, '');
    expect(summary).toContain('Delivery\u20b949.00');
    expect(summary).toContain('Add\u20b9399moreforfreedelivery.');
    expect(summary).toContain('Total\u20b9167.00');
    expect((page.querySelector('.summary-panel button') as HTMLButtonElement).disabled).toBeFalse();
  });

  it('offers a retry action after the cart request fails', () => {
    const fixture = TestBed.createComponent(CartComponent);
    fixture.detectChanges();
    http.expectOne('/api/v1/wishlist').flush({
      success: true,
      status: 200,
      message: 'ok',
      timestamp: '',
      data: []
    });
    http.expectOne('/api/v1/cart').flush(
      { success: false, status: 503, message: 'Unavailable', timestamp: '', data: null },
      { status: 503, statusText: 'Service Unavailable' }
    );
    fixture.detectChanges();

    const page = fixture.nativeElement as HTMLElement;
    expect(page.querySelector('[role="alert"]')?.textContent).toContain("We couldn't load your bag");
    expect(page.textContent).not.toContain('Your bag is empty');
    const retryButton = page.querySelector('.cart-load-error button') as HTMLButtonElement;
    expect(retryButton?.textContent?.trim()).toBe('Try again');
    retryButton.click();
    fixture.detectChanges();

    expect(page.querySelector('[role="status"]')?.textContent).toContain('Loading your bag');
    http.expectOne('/api/v1/cart').flush({ success: true, status: 200, message: 'ok', timestamp: '', data: emptyCart });
    fixture.detectChanges();
    expect(page.querySelector('.empty-cart h2')?.textContent?.trim()).toBe('Your bag is empty');
  });
});


