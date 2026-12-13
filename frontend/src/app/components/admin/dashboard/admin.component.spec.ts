import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap } from '@angular/router';
import { BehaviorSubject } from 'rxjs';
import { of, throwError } from 'rxjs';
import type { AdminDashboardAnalyticsDto, AdminDashboardDto } from '../../../dto/admin/admin-dashboard.dto';
import type { OrderSummaryDto, PageDto, ProductDto } from '../../../dto/shared';
import { AdminComponent } from './admin.component';
import { AdminService } from '../../../services/admin/admin.service';
import { ProductService } from '../../../services/shared/product.service';
import { AuthService } from '../../../services/user/auth.service';
import { ToastService } from '../../../services/shared/toast.service';
import { AdminProductsStore } from '../admin-products.store';
import { AdminOrdersStore } from '../admin-orders.store';

describe('AdminComponent business overview', () => {
  const dashboard: AdminDashboardDto = {
    totalRevenue: 12500,
    totalOrders: 8,
    pendingOrders: 2,
    totalProducts: 12,
    lowStockProducts: 1,
    lowStockProductList: [{
      id: 7,
      sku: 'LOW-7',
      title: 'Low-stock notebook',
      price: 100,
      mrp: 120,
      discountPercent: 17,
      averageRating: 4,
      reviewCount: 3,
      stockQuantity: 4,
      availableStockQuantity: 2,
      isPrimeEligible: false
    }],
    totalUsers: 5
  };

  const order: OrderSummaryDto = {
    id: 21,
    orderNumber: 'ORD-2026-00021',
    customerName: 'Aarav Sharma',
    status: 'PAID',
    itemCount: 2,
    grandTotal: 349,
    createdAt: '2026-12-10T08:00:00Z',
    paymentMethod: 'UPI',
    paymentStatus: 'SUCCEEDED',
    primaryItemTitle: 'Aurora ANC Wireless Over-Ear Headphones',
    primaryItemImageUrl: 'https://example.com/headphones.png'
  };

  const analytics: AdminDashboardAnalyticsDto = {
    range: '30d', periodStart: '2026-11-10', periodEndExclusive: '2026-12-10',
    previousPeriodStart: '2026-10-11', previousPeriodEndExclusive: '2026-11-10', timezone: 'Asia/Kolkata',
    revenue: { current: 12500, previous: 10000, changePercent: 25 },
    orders: { current: 8, previous: 6, changePercent: 33.3 },
    activeCustomers: { current: 5, previous: 4, changePercent: 25 },
    conversionTrackingAvailable: false, conversionRatePercent: null,
    series: [{ bucketStart: '2026-12-01', label: 'Dec 1', capturedRevenue: 12500, orders: 8 }],
    orderStatuses: [{ status: 'PAID', count: 8 }], topProducts: []
  };

  const page = <T>(content: readonly T[]): PageDto<T> => ({
    content,
    pagination: { page: 0, size: 100, totalElements: content.length, totalPages: 1, last: true }
  });

  let adminApi: jasmine.SpyObj<AdminService>;
  let productApi: jasmine.SpyObj<ProductService>;
  let toast: jasmine.SpyObj<ToastService>;
  let routeParams: BehaviorSubject<ReturnType<typeof convertToParamMap>>;

  beforeEach(async () => {
    adminApi = jasmine.createSpyObj<AdminService>('AdminService', [
      'getDashboard', 'getDashboardAnalytics', 'listProducts', 'listOrders', 'listUsers'
    ]);
    productApi = jasmine.createSpyObj<ProductService>('ProductService', ['listCategories']);
    toast = jasmine.createSpyObj<ToastService>('ToastService', ['showError', 'showSuccess']);
    routeParams = new BehaviorSubject(convertToParamMap({}));
    adminApi.getDashboard.and.returnValue(of(dashboard));
    adminApi.getDashboardAnalytics.and.returnValue(of(analytics));
    adminApi.listProducts.and.returnValue(of(page([])));
    adminApi.listOrders.and.returnValue(of(page([order])));
    adminApi.listUsers.and.returnValue(of(page([{
      id: 99,
      fullName: 'Store Administrator',
      email: 'admin@example.test',
      role: 'ADMIN' as const,
      enabled: true
    }])));
    productApi.listCategories.and.returnValue(of([]));

    const router = jasmine.createSpyObj<Router>('Router', ['navigate'], { url: '/admin' });
    await TestBed.configureTestingModule({
      imports: [AdminComponent],
      providers: [
        AdminProductsStore,
        AdminOrdersStore,
        { provide: ActivatedRoute, useValue: { paramMap: routeParams.asObservable() } },
        { provide: Router, useValue: router },
        { provide: AdminService, useValue: adminApi },
        { provide: ProductService, useValue: productApi },
        { provide: AuthService, useValue: { currentUser: () => ({ id: 99 }) } },
        { provide: ToastService, useValue: toast }
      ]
    }).compileComponents();
  });

  afterEach(() => TestBed.resetTestingModule());

  it('shows API-backed business metrics, an order activity row, and a low-stock action', () => {
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();

    const pageElement = fixture.nativeElement as HTMLElement;
    expect(pageElement.querySelector('h1')?.textContent?.trim()).toBe('Overview');
    expect(pageElement.textContent).toContain('₹12,500');
    expect(pageElement.textContent).toContain('8');
    expect(pageElement.textContent).toContain('Recent orders');
    expect(pageElement.textContent).toContain('+33.3%');
    expect(pageElement.textContent).toContain('Low-stock notebook');
    expect(pageElement.textContent).toContain('ORD-2026-00021');
    expect(pageElement.textContent).toContain('Aarav Sharma');
    expect(pageElement.textContent).toContain('Aurora ANC Wireless Over-Ear Headphones');
    expect(adminApi.getDashboard).toHaveBeenCalled();
    expect(adminApi.listOrders).toHaveBeenCalledWith(undefined, 0, 50);
  });

  it('opens order management from the recent-orders action', () => {
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();

    const action = (fixture.nativeElement as HTMLElement).querySelector<HTMLAnchorElement>('.recent-orders-panel a[routerLink="/admin/orders"]');
    expect(action).toBeDefined();
    expect(action?.textContent?.trim()).toBe('View all');
  });

  it('labels the chart scale and makes revenue bars keyboard accessible', () => {
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();
    const element = fixture.nativeElement as HTMLElement;
    expect(element.querySelectorAll('.chart-baseline').length).toBe(3);
    expect(element.querySelector('.chart-axis')?.textContent).toContain('12,500');
    const bar = element.querySelector('.chart-bar');
    expect(bar?.getAttribute('tabindex')).toBe('0');
    expect(bar?.getAttribute('aria-label')).toContain('Dec 1');
    bar?.dispatchEvent(new Event('focus'));
    fixture.detectChanges();
    expect(element.querySelector('.chart-tooltip')?.textContent).toContain('Dec 1');
  });

  it('renders the section selected by its admin route', () => {
    routeParams.next(convertToParamMap({ section: 'products' }));
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();
    const pageElement = fixture.nativeElement as HTMLElement;
    expect(pageElement.querySelector('h1')?.textContent?.trim()).toBe('Products');
    expect(pageElement.querySelector('#admin-panel-products')).not.toBeNull();
    expect(pageElement.querySelector('#admin-panel-overview')).toBeNull();
  });

  it('shows a retryable overview error instead of leaving an endless loading state', () => {
    adminApi.getDashboard.and.returnValues(throwError(() => new Error('Network unavailable')), of(dashboard));
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();

    const pageElement = fixture.nativeElement as HTMLElement;
    expect(pageElement.querySelector('[role="alert"]')?.textContent).toContain('Network unavailable');
    pageElement.querySelector<HTMLButtonElement>('[role="alert"] button')?.click();
    fixture.detectChanges();

    expect(pageElement.querySelector('[role="alert"]')).toBeNull();
    expect(pageElement.textContent).toContain('Low-stock notebook');
  });

  it('uses server page metadata to navigate through the complete product catalog', () => {
    const product: ProductDto = {
      id: 31,
      sku: 'NOTE-31',
      title: 'Everyday notebook',
      description: 'A ruled paper notebook for daily notes.',
      price: 100,
      mrp: 120,
      discountPercent: 17,
      averageRating: 0,
      reviewCount: 0,
      gstRatePercent: 12,
      ratingHistogram: {},
      stockQuantity: 30,
      availableStockQuantity: 30,
      isPrimeEligible: true,
      active: true,
      createdAt: '2026-12-10T08:00:00Z'
    };
    adminApi.listProducts.and.returnValues(
      of({ content: [product], pagination: { page: 0, size: 50, totalElements: 51, totalPages: 2, last: false } }),
      of({ content: [product], pagination: { page: 1, size: 50, totalElements: 51, totalPages: 2, last: true } })
    );
    routeParams.next(convertToParamMap({ section: 'products' }));
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();
    const pageElement = fixture.nativeElement as HTMLElement;

    const nextButton = pageElement.querySelector<HTMLButtonElement>('[aria-label="Product pages"] button:last-child');
    expect(pageElement.querySelector('#admin-panel-products .result-count')?.textContent?.trim()).toBe('51 products');
    expect(pageElement.querySelector('[aria-label="Product pages"]')?.textContent).toContain('Page 1 of 2');
    expect(nextButton?.disabled).toBeFalse();
    nextButton?.click();
    fixture.detectChanges();

    expect(adminApi.listProducts).toHaveBeenCalledWith(undefined, 1, 50);
    expect(pageElement.querySelector('[aria-label="Product pages"]')?.textContent).toContain('Page 2 of 2');
  });

  it('does not offer role or disable controls for the signed-in administrator', () => {
    routeParams.next(convertToParamMap({ section: 'customers' }));
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();

    const pageElement = fixture.nativeElement as HTMLElement;
    const adminRow = Array.from(pageElement.querySelectorAll('tbody tr'))
      .find((row) => row.textContent?.includes('admin@example.test'));
    expect(adminRow?.textContent).toContain('Signed-in admin');
    expect(adminRow?.querySelectorAll('button').length).toBe(0);
  });
});
