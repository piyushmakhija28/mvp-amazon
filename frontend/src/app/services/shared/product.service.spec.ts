import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ProductService } from './product.service';

describe('ProductService catalog filters', () => {
  let service: ProductService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [ProductService, provideHttpClient(), provideHttpClientTesting()]
    });
    service = TestBed.inject(ProductService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('passes the discount threshold alongside other catalog filters and pagination', () => {
    let completed = false;
    service.listProducts({
      q: 'headphones', categoryId: 4, minPrice: 500, maxPrice: 5000,
      minRating: 4, minDiscountPercent: 30, inStockOnly: true,
      sortBy: 'price_asc', page: 2, size: 12
    }).subscribe(() => completed = true);

    const request = http.expectOne((req) => req.url === '/api/v1/products');
    expect(request.request.params.get('q')).toBe('headphones');
    expect(request.request.params.get('categoryId')).toBe('4');
    expect(request.request.params.get('minPrice')).toBe('500');
    expect(request.request.params.get('maxPrice')).toBe('5000');
    expect(request.request.params.get('minRating')).toBe('4');
    expect(request.request.params.get('minDiscountPercent')).toBe('30');
    expect(request.request.params.get('inStockOnly')).toBe('true');
    expect(request.request.params.get('sortBy')).toBe('price_asc');
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('12');
    request.flush({ success: true, status: 200, message: 'ok', timestamp: '', data: { content: [], pagination: { page: 2, size: 12, totalElements: 0, totalPages: 0, last: true } } });
    expect(completed).toBeTrue();
  });

  it('omits an unset discount threshold instead of sending an empty or zero filter', () => {
    service.listProducts({ page: 0, size: 12 }).subscribe();
    const request = http.expectOne((req) => req.url === '/api/v1/products');
    expect(request.request.params.has('minDiscountPercent')).toBeFalse();
    request.flush({ success: true, status: 200, message: 'ok', timestamp: '', data: { content: [], pagination: { page: 0, size: 12, totalElements: 0, totalPages: 0, last: true } } });
  });
});
