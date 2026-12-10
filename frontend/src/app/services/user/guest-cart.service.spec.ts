import { TestBed } from '@angular/core/testing';
import { GuestCartService } from './guest-cart.service';

describe('GuestCartService', () => {
  beforeEach(() => {
    localStorage.removeItem('amazon_mvp_guest_cart');
    TestBed.configureTestingModule({ providers: [GuestCartService] });
  });

  it('persists bounded guest quantities and keeps a stable merge key for retries', () => {
    const service = TestBed.inject(GuestCartService);

    expect(service.addItem(42, 2)).toBeTrue();
    const original = service.mergeSnapshot();
    expect(original?.items).toEqual([{ productId: 42, quantity: 2 }]);
    expect(service.addItem(42, 3)).toBeTrue();
    expect(service.mergeSnapshot()?.mergeId).toBe(original?.mergeId);
    expect(service.itemCount()).toBe(5);
    expect(localStorage.getItem('amazon_mvp_guest_cart')).toContain('"quantity":5');
  });

  it('rejects invalid IDs, quantities, and increments above the backend limit', () => {
    const service = TestBed.inject(GuestCartService);

    expect(service.addItem(0)).toBeFalse();
    expect(service.addItem(7, 0)).toBeFalse();
    expect(service.addItem(7, 21)).toBeFalse();
    expect(service.addItem(7, 20)).toBeTrue();
    expect(service.addItem(7)).toBeFalse();
    expect(service.itemCount()).toBe(20);
  });

  it('creates a fresh merge key and clears local items after a confirmed merge', () => {
    const service = TestBed.inject(GuestCartService);
    service.addItem(3);

    service.clear();

    expect(service.itemCount()).toBe(0);
    expect(service.mergeSnapshot()).toBeNull();
    expect(JSON.parse(localStorage.getItem('amazon_mvp_guest_cart') ?? '{}').items).toEqual([]);
  });

  it('sets and removes guest drawer quantities while rejecting invalid or missing lines', () => {
    const service = TestBed.inject(GuestCartService);
    service.addItem(17, 2);

    expect(service.setQuantity(17, 4)).toBeTrue();
    expect(service.itemCount()).toBe(4);
    expect(service.setQuantity(17, 0)).toBeFalse();
    expect(service.setQuantity(99, 1)).toBeFalse();
    expect(service.setQuantity(17, 21)).toBeFalse();
    expect(service.mergeSnapshot()?.items).toEqual([{ productId: 17, quantity: 4 }]);

    service.removeItem(17);
    expect(service.itemCount()).toBe(0);
    expect(service.mergeSnapshot()).toBeNull();
  });
});
