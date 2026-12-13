import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import type { ProductSummaryDto } from '../../../dto/shared';
import { ProductCardComponent } from './product-card.component';

describe('ProductCardComponent inventory availability', () => {
  function createProduct(availableStockQuantity: number): ProductSummaryDto {
    return {
      id: 1,
      sku: 'STOCK-1',
      title: 'Reservation-aware product',
      price: 100,
      mrp: 100,
      discountPercent: 0,
      averageRating: 0,
      reviewCount: 0,
      stockQuantity: 10,
      availableStockQuantity,
      isPrimeEligible: false
    };
  }

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ProductCardComponent],
      providers: [provideRouter([])]
    }).compileComponents();
  });

  it('disables purchase when all physical units are reserved', () => {
    const fixture = TestBed.createComponent(ProductCardComponent);
    fixture.componentRef.setInput('product', createProduct(0));
    fixture.detectChanges();

    const card = fixture.nativeElement as HTMLElement;
    expect((card.querySelector('.add-cart-btn') as HTMLButtonElement).disabled).toBeTrue();
    expect(card.querySelector('.add-cart-btn')?.textContent?.trim()).toBe('Out of stock');
    expect(card.querySelector('.add-cart-btn')?.getAttribute('aria-disabled')).toBe('true');
  });

  it('shows the remaining sellable units rather than physical stock', () => {
    const fixture = TestBed.createComponent(ProductCardComponent);
    fixture.componentRef.setInput('product', createProduct(3));
    fixture.detectChanges();

    const card = fixture.nativeElement as HTMLElement;
    expect(card.querySelector('.badge-warning')?.textContent?.trim()).toBe('Only 3 left');
    expect((card.querySelector('.add-cart-btn') as HTMLButtonElement).disabled).toBeFalse();
  });

  it('provides a useful local fallback when a product has no image', () => {
    const fixture = TestBed.createComponent(ProductCardComponent);
    fixture.componentRef.setInput('product', createProduct(4));
    fixture.detectChanges();

    const card = fixture.nativeElement as HTMLElement;
    expect(card.querySelector('.image-fallback')).not.toBeNull();
    expect(card.querySelector('.media-link')?.getAttribute('aria-label')).toBe('View Reservation-aware product');
    expect(card.querySelector('img')).toBeNull();
  });

  it('replaces a failed product image with the fallback state', () => {
    const fixture = TestBed.createComponent(ProductCardComponent);
    fixture.componentRef.setInput('product', { ...createProduct(4), imageUrl: 'https://example.test/product.jpg' });
    fixture.detectChanges();

    (fixture.nativeElement.querySelector('img') as HTMLImageElement).dispatchEvent(new Event('error'));
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.image-fallback')).not.toBeNull();
    expect(fixture.nativeElement.querySelector('img')).toBeNull();
  });

  it('tries a newly configured image after a previously broken URL changes', () => {
    const fixture = TestBed.createComponent(ProductCardComponent);
    fixture.componentRef.setInput('product', { ...createProduct(4), imageUrl: 'https://example.test/broken.jpg' });
    fixture.detectChanges();
    (fixture.nativeElement.querySelector('img') as HTMLImageElement).dispatchEvent(new Event('error'));
    fixture.detectChanges();

    fixture.componentRef.setInput('product', { ...createProduct(4), imageUrl: 'https://example.test/repaired.jpg' });
    fixture.detectChanges();
    expect((fixture.nativeElement.querySelector('img') as HTMLImageElement)?.getAttribute('src')).toBe('https://example.test/repaired.jpg');
  });

  it('communicates the saved product by name and exposes its pressed state', () => {
    const fixture = TestBed.createComponent(ProductCardComponent);
    fixture.componentRef.setInput('product', createProduct(4));
    fixture.componentRef.setInput('inWishlist', true);
    fixture.detectChanges();

    const button = fixture.nativeElement.querySelector('.wishlist-btn') as HTMLButtonElement;
    expect(button.getAttribute('aria-label')).toBe('Remove Reservation-aware product from saved items');
    expect(button.getAttribute('aria-pressed')).toBe('true');
  });

  it('prevents duplicate cart requests while an add is pending', () => {
    const fixture = TestBed.createComponent(ProductCardComponent);
    fixture.componentRef.setInput('product', createProduct(4));
    fixture.componentRef.setInput('addingToCart', true);
    fixture.detectChanges();

    const button = fixture.nativeElement.querySelector('.add-cart-btn') as HTMLButtonElement;
    expect(button.disabled).toBeTrue();
    expect(button.getAttribute('aria-busy')).toBe('true');
    expect(button.textContent?.trim()).toBe('Add to bag');
    expect(button.querySelector('.button-spinner')).not.toBeNull();
  });
});
