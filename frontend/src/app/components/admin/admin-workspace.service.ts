import { Injectable, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import type {
  AdminDashboardAnalyticsDto,
  AdminDashboardDto,
} from '../../dto/admin/admin-dashboard.dto';
import type {
  AdminReviewDto,
  InventoryAdjustmentDto,
  InventoryAdjustmentReason,
} from '../../dto/admin/admin-operations.dto';
import type {
  CategoryDto,
  CouponDto,
  OrderStatus,
  OrderSummaryDto,
  ProductDto,
  ReturnRequestDto,
  ReturnStatus,
  SupportTicketDto,
  SupportTicketPriority,
  SupportTicketStatus,
  UserRole,
  UserSummaryDto,
} from '../../dto/shared';
import type {
  CategoryForm,
  CouponForm,
} from '../../forms/admin/category-coupon.form';
import type {
  ProductCreateForm,
  ProductUpdateForm,
} from '../../forms/admin/product.form';
import { AdminService } from '../../services/admin/admin.service';
import { ProductService } from '../../services/shared/product.service';
import { AuthService } from '../../services/user/auth.service';
import { ToastService } from '../../services/shared/toast.service';
import { productImageError } from './sections/product-image.utils';

type AdminSection =
  | 'overview'
  | 'products'
  | 'inventory-audit'
  | 'categories'
  | 'coupons'
  | 'orders'
  | 'returns'
  | 'reviews'
  | 'tickets'
  | 'users';

/**
 * Store administrator portal for KPI monitoring, catalog CRUD, and order fulfillment updates.
 */
@Injectable()
export class AdminWorkspaceService {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly adminService = inject(AdminService);
  private readonly productService = inject(ProductService);
  private readonly authService = inject(AuthService);
  private readonly toastService = inject(ToastService);
  public readonly confirmation = signal<{
    readonly heading: string;
    readonly detail: string;
    readonly confirmLabel: string;
    readonly action: () => void;
  } | null>(null);
  public readonly adminSearch = signal('');

  public setAdminSearch(value: string): void {
    this.adminSearch.set(value);
  }

  public filterAdminRows<T>(rows: readonly T[]): readonly T[] {
    const query = this.adminSearch().trim().toLocaleLowerCase();
    if (!query) return rows;
    return rows.filter((row) =>
      JSON.stringify(row).toLocaleLowerCase().includes(query),
    );
  }

  public requestConfirmation(
    heading: string,
    detail: string,
    action: () => void,
    confirmLabel = 'Confirm',
  ): void {
    this.confirmation.set({ heading, detail, action, confirmLabel });
  }

  public cancelConfirmation(): void {
    this.confirmation.set(null);
  }

  public acceptConfirmation(): void {
    const pending = this.confirmation();
    this.confirmation.set(null);
    pending?.action();
  }

  public readonly dashboard = signal<AdminDashboardDto | null>(null);
  public readonly analytics = signal<AdminDashboardAnalyticsDto | null>(
    null,
  );
  public readonly analyticsLoading = signal(false);
  public readonly analyticsError = signal<string | null>(null);
  public readonly analyticsRange = signal<'7d' | '30d' | '12m'>('30d');
  public readonly products = signal<readonly ProductDto[]>([]);
  public readonly categories = signal<readonly CategoryDto[]>([]);
  public readonly orders = signal<readonly OrderSummaryDto[]>([]);
  public readonly users = signal<readonly UserSummaryDto[]>([]);
  public readonly dashboardLoading = signal(false);
  public readonly dashboardError = signal<string | null>(null);
  public readonly productsLoading = signal(false);
  public readonly productsError = signal<string | null>(null);
  public readonly ordersLoading = signal(false);
  public readonly ordersError = signal<string | null>(null);
  public readonly usersLoading = signal(false);
  public readonly usersError = signal<string | null>(null);
  public readonly productPage = signal(0);
  public readonly productTotalElements = signal(0);
  public readonly productTotalPages = signal(0);
  public readonly orderPage = signal(0);
  public readonly orderTotalElements = signal(0);
  public readonly orderTotalPages = signal(0);
  public readonly selectedOrderId = signal<number | null>(null);
  public readonly userPage = signal(0);
  public readonly userTotalElements = signal(0);
  public readonly userTotalPages = signal(0);
  public readonly codCollectionReferences = signal<
    Readonly<Record<number, string>>
  >({});
  public readonly shipmentDrafts = signal<
    Readonly<
      Record<
        number,
        {
          readonly shippingCarrier: string;
          readonly trackingNumber: string;
          readonly trackingUrl: string;
        }
      >
    >
  >({});
  public readonly pageSize = 50;
  public readonly activeTab = signal<
    | 'overview'
    | 'products'
    | 'inventory-audit'
    | 'categories'
    | 'coupons'
    | 'orders'
    | 'returns'
    | 'reviews'
    | 'tickets'
    | 'users'
  >('overview');
  public readonly mobileSidebarOpen = signal(false);
  public readonly mobileSidebarViewport = signal(
    typeof window !== 'undefined' && window.innerWidth <= 820,
  );
  public readonly adminCategories = signal<readonly CategoryDto[]>([]);
  public readonly categoriesLoading = signal(false);
  public readonly categoriesError = signal<string | null>(null);
  public readonly showCategoryForm = signal(false);
  public readonly editingCategoryId = signal<number | null>(null);
  public categoryForm: CategoryForm = {
    name: '',
    slug: '',
    description: '',
    displayOrder: 0,
    active: true,
  };

  public readonly coupons = signal<readonly CouponDto[]>([]);
  public readonly couponsLoading = signal(false);
  public readonly couponsError = signal<string | null>(null);
  public readonly couponPage = signal(0);
  public readonly couponTotalElements = signal(0);
  public readonly couponTotalPages = signal(0);
  public readonly showCouponForm = signal(false);
  public readonly editingCouponId = signal<number | null>(null);
  public couponForm: CouponForm = this.emptyCouponForm();

  public readonly returns = signal<readonly ReturnRequestDto[]>([]);
  public readonly returnsLoading = signal(false);
  public readonly returnsError = signal<string | null>(null);
  public readonly returnPage = signal(0);
  public readonly returnTotalElements = signal(0);
  public readonly returnTotalPages = signal(0);
  public returnStatusFilter: ReturnStatus | '' = '';

  public readonly inventoryAdjustments = signal<
    readonly InventoryAdjustmentDto[]
  >([]);
  public readonly inventoryAdjustmentsLoading = signal(false);
  public readonly inventoryAdjustmentsError = signal<string | null>(null);
  public readonly inventoryPage = signal(0);
  public readonly inventoryTotalElements = signal(0);
  public readonly inventoryTotalPages = signal(0);
  public inventoryProductFilter: number | '' = '';
  public adjustmentProductId: number | null = null;
  public adjustmentReasonCode: InventoryAdjustmentReason = 'RESTOCK';
  public adjustmentDelta = 1;
  public adjustmentNote = '';
  public readonly showInventoryAdjustmentForm = signal(false);
  public readonly adjustmentReasonCodes: readonly InventoryAdjustmentReason[] =
    ['RESTOCK', 'DAMAGED', 'SHRINKAGE', 'RETURN_RESTOCK', 'CORRECTION'];

  public readonly adminReviews = signal<readonly AdminReviewDto[]>([]);
  public readonly adminReviewsLoading = signal(false);
  public readonly adminReviewsError = signal<string | null>(null);
  public readonly reviewPage = signal(0);
  public readonly reviewTotalElements = signal(0);
  public readonly reviewTotalPages = signal(0);
  public reviewHiddenFilter: 'all' | 'visible' | 'hidden' = 'all';
  public readonly reviewModerationReasons = signal<
    Readonly<Record<number, string>>
  >({});

  public readonly adminTickets = signal<readonly SupportTicketDto[]>([]);
  public readonly adminTicketsLoading = signal(false);
  public readonly adminTicketsError = signal<string | null>(null);
  public readonly ticketPage = signal(0);
  public readonly ticketTotalElements = signal(0);
  public readonly ticketTotalPages = signal(0);
  public readonly selectedAdminTicketLoading = signal(false);
  public readonly selectedAdminTicketError = signal<string | null>(null);
  public readonly selectedAdminTicketId = signal<number | null>(null);
  public readonly selectedAdminTicket = signal<SupportTicketDto | null>(
    null,
  );
  public ticketStatusFilter: SupportTicketStatus | '' = '';
  public ticketPriorityFilter: SupportTicketPriority | '' = '';
  public adminTicketReply = '';
  public adminTicketStatusDraft: SupportTicketStatus = 'IN_PROGRESS';
  public adminTicketResolutionNote = '';
  public readonly showProductForm = signal<boolean>(false);
  public productActiveFilter: 'all' | 'active' | 'archived' = 'all';
  public readonly editingProductId = signal<number | null>(null);

  public orderStatusFilter: OrderStatus | '' = '';
  public readonly orderStatuses: readonly OrderStatus[] = [
    'PLACED',
    'PAYMENT_PENDING',
    'PAID',
    'CONFIRMED',
    'SHIPPED',
    'DELIVERED',
    'CANCELLED',
  ];

  /** Restricts the editor to transitions accepted by the backend state machine. */
  public orderStatusOptions(current: OrderStatus): readonly OrderStatus[] {
    switch (current) {
      case 'PLACED':
        return ['PLACED', 'PAYMENT_PENDING', 'CANCELLED'];
      case 'PAYMENT_PENDING':
        return ['PAYMENT_PENDING', 'CANCELLED'];
      case 'PAID':
        return ['PAID', 'CONFIRMED', 'CANCELLED'];
      case 'CONFIRMED':
        return ['CONFIRMED', 'SHIPPED', 'CANCELLED'];
      case 'SHIPPED':
        return ['SHIPPED', 'DELIVERED'];
      case 'DELIVERED':
        return ['DELIVERED'];
      case 'CANCELLED':
        return ['CANCELLED'];
    }
  }

  public productForm: ProductCreateForm = this.emptyProductForm();
  public productGalleryUrls: string[] = [];
  public readonly productImageError = signal<string | null>(null);

  public addProductGalleryUrl(): void {
    if (this.productGalleryUrls.length < 8) this.productGalleryUrls.push('');
  }

  public removeProductGalleryUrl(index: number): void {
    this.productGalleryUrls.splice(index, 1);
    this.productImageError.set(null);
  }

  /**
   * Loads admin dashboard KPIs, categories, products, and platform orders.
   */
  initialize(): void {
    this.loadDashboard();
    this.loadCategories();
    this.loadProducts();
    this.loadOrders();
    this.loadUsers();
    this.route.paramMap.subscribe((params) => {
      const slug = params.get('section');
      const section = this.sectionFromSlug(slug);
      if (!section) {
        void this.router.navigate(['/admin']);
        return;
      }
      this.activateSection(section);
    });
  }

  public sectionTitle(): string {
    const titles: Record<AdminSection, string> = {
      overview: 'Overview',
      products: 'Products',
      'inventory-audit': 'Inventory ledger',
      categories: 'Categories',
      coupons: 'Coupons',
      orders: 'Orders',
      returns: 'Returns',
      reviews: 'Reviews',
      tickets: 'Support tickets',
      users: 'Customers',
    };
    return titles[this.activeTab()];
  }

  public statusTone(
    status: string,
  ): 'badge-success' | 'badge-warning' | 'badge-error' | 'badge-info' {
    const value = status.toUpperCase();
    if (
      [
        'DELIVERED',
        'PAID',
        'REFUNDED',
        'EXCHANGED',
        'RESOLVED',
        'CLOSED',
        'VISIBLE',
        'ENABLED',
        'APPROVED',
        'ACTIVE',
      ].includes(value)
    ) {
      return 'badge-success';
    }
    if (
      [
        'REQUESTED',
        'OPEN',
        'IN_PROGRESS',
        'WAITING_ON_CUSTOMER',
        'PAYMENT_PENDING',
        'PLACED',
        'LOW',
        'MEDIUM',
      ].includes(value)
    ) {
      return 'badge-warning';
    }
    if (
      [
        'CANCELLED',
        'DECLINED',
        'HIDDEN',
        'DISABLED',
        'URGENT',
        'HIGH',
        'OUT_OF_STOCK',
      ].includes(value)
    ) {
      return 'badge-error';
    }
    return 'badge-info';
  }

  /** Formats an exclusive API end date as the final included calendar day for display. */
  public inclusivePeriodEnd(exclusiveDate: string): Date {
    const [year, month, day] = exclusiveDate
      .slice(0, 10)
      .split('-')
      .map(Number);
    return new Date(Date.UTC(year, month - 1, day - 1, 12));
  }

  public navigateSection(section: AdminSection): void {
    const slug = this.slugForSection(section);
    const destination = slug ? ['/admin', slug] : ['/admin'];
    this.activeTab.set(section);
    this.mobileSidebarOpen.set(false);
    const targetUrl = slug ? `/admin/${slug}` : '/admin';
    const alreadyThere = this.router.url === targetUrl;
    void this.router.navigate(destination);
    if (alreadyThere) this.activateSection(section);
  }

  public toggleMobileSidebar(): void {
    this.mobileSidebarOpen.update((open) => !open);
  }
  public closeMobileSidebar(): void {
    this.mobileSidebarOpen.set(false);
  }
  public updateMobileSidebarViewport(): void {
    this.mobileSidebarViewport.set(window.innerWidth <= 820);
    if (!this.mobileSidebarViewport()) this.closeMobileSidebar();
  }
  public handleEscape(event: KeyboardEvent): void {
    if (event.key !== 'Escape') return;
    if (this.mobileSidebarOpen()) this.closeMobileSidebar();
    this.showProductForm.set(false);
    this.showCategoryForm.set(false);
    this.showCouponForm.set(false);
    this.showInventoryAdjustmentForm.set(false);
    this.selectedOrderId.set(null);
    this.selectedAdminTicket.set(null);
    this.cancelConfirmation();
  }

  private activateSection(section: AdminSection): void {
    this.activeTab.set(section);
    this.adminSearch.set('');
    this.selectedOrderId.set(null);
    switch (section) {
      case 'overview':
        if (this.orderStatusFilter !== '') {
          this.orderStatusFilter = '';
          this.orderPage.set(0);
          this.loadOrders();
        }
        break;
      case 'categories':
        this.loadAdminCategories();
        break;
      case 'coupons':
        this.loadCoupons();
        break;
      case 'inventory-audit':
        if (this.adjustmentProductId === null && this.products().length > 0)
          this.adjustmentProductId = this.products()[0].id;
        this.loadInventoryAdjustments();
        break;
      case 'returns':
        this.loadReturns();
        break;
      case 'reviews':
        this.loadAdminReviews();
        break;
      case 'tickets':
        this.loadAdminTickets();
        break;
    }
  }

  private sectionFromSlug(slug: string | null): AdminSection | null {
    if (slug === null) return 'overview';
    const sections: Record<string, AdminSection> = {
      products: 'products',
      'inventory-ledger': 'inventory-audit',
      'inventory-audit': 'inventory-audit',
      categories: 'categories',
      coupons: 'coupons',
      orders: 'orders',
      returns: 'returns',
      reviews: 'reviews',
      'support-tickets': 'tickets',
      tickets: 'tickets',
      customers: 'users',
      users: 'users',
    };
    return sections[slug] ?? null;
  }

  private slugForSection(section: AdminSection): string {
    return (
      {
        overview: '',
        products: 'products',
        'inventory-audit': 'inventory-ledger',
        categories: 'categories',
        coupons: 'coupons',
        orders: 'orders',
        returns: 'returns',
        reviews: 'reviews',
        tickets: 'support-tickets',
        users: 'customers',
      } as const
    )[section];
  }

  public openCategoriesTab(): void {
    this.navigateSection('categories');
  }

  public loadAdminCategories(): void {
    this.categoriesLoading.set(true);
    this.categoriesError.set(null);
    this.adminService.listCategories().subscribe({
      next: (cats) => {
        this.adminCategories.set(cats);
        this.categories.set(cats.filter((c) => c.active !== false));
        this.categoriesLoading.set(false);
      },
      error: (err: Error) => {
        this.categoriesError.set(err.message || 'Categories could not be loaded.');
        this.categoriesLoading.set(false);
        this.toastService.showError(err.message);
      },
    });
  }

  public openNewCategoryForm(): void {
    this.editingCategoryId.set(null);
    this.categoryForm = {
      name: '',
      slug: '',
      description: '',
      displayOrder: 0,
      active: true,
    };
    this.showCategoryForm.set(true);
  }

  public editCategory(category: CategoryDto): void {
    this.editingCategoryId.set(category.id);
    this.categoryForm = {
      name: category.name,
      slug: category.slug,
      description: category.description ?? '',
      displayOrder: category.displayOrder ?? 0,
      active: category.active ?? true,
    };
    this.showCategoryForm.set(true);
  }

  public saveCategory(): void {
    const editingId = this.editingCategoryId();
    const request$ =
      editingId !== null
        ? this.adminService.updateCategory(editingId, this.categoryForm)
        : this.adminService.createCategory(this.categoryForm);
    request$.subscribe({
      next: () => {
        this.showCategoryForm.set(false);
        this.loadAdminCategories();
        this.toastService.showSuccess(
          editingId !== null ? 'Category updated.' : 'Category created.',
        );
      },
      error: (err: Error) => this.toastService.showError(err.message),
    });
  }

  public archiveOrDeleteCategory(categoryId: number): void {
    this.requestConfirmation(
      'Archive category',
      'The category will no longer appear in the storefront.',
      () => this.archiveCategory(categoryId),
      'Archive',
    );
  }

  private archiveCategory(categoryId: number): void {
    this.adminService.deleteCategory(categoryId).subscribe({
      next: () => {
        this.loadAdminCategories();
        this.toastService.showInfo('Category archived or deleted.');
      },
      error: (err: Error) => this.toastService.showError(err.message),
    });
  }

  public openCouponsTab(): void {
    this.navigateSection('coupons');
  }

  public openReturnsTab(): void {
    this.navigateSection('returns');
  }

  public loadReturns(): void {
    this.returnsLoading.set(true);
    this.returnsError.set(null);
    const status = this.returnStatusFilter || undefined;
    this.adminService
      .listReturns(status, this.returnPage(), this.pageSize)
      .subscribe({
        next: (page) => {
          this.returns.set(page.content);
          this.returnPage.set(page.pagination.page);
          this.returnTotalElements.set(page.pagination.totalElements);
          this.returnTotalPages.set(page.pagination.totalPages);
          this.returnsLoading.set(false);
        },
        error: (err: Error) => {
          this.returnsError.set(
            err.message || 'Return requests could not be loaded.',
          );
          this.returnsLoading.set(false);
          this.toastService.showError(err.message);
        },
      });
  }

  public changeReturnPage(page: number): void {
    if (page < 0 || page >= this.returnTotalPages()) return;
    this.returnPage.set(page);
    this.loadReturns();
  }

  public updateReturnFilter(status: ReturnStatus | ''): void {
    this.returnStatusFilter = status;
    this.returnPage.set(0);
    this.loadReturns();
  }

  public processReturn(
    returnId: number,
    status: ReturnStatus,
    restock = false,
  ): void {
    if (status === 'DECLINED') {
      this.requestConfirmation(
        'Decline return',
        'This return request will be marked as declined.',
        () => this.processReturnNow(returnId, status, restock),
        'Decline',
      );
      return;
    }
    this.processReturnNow(returnId, status, restock);
  }

  private processReturnNow(
    returnId: number,
    status: ReturnStatus,
    restock: boolean,
  ): void {
    this.adminService
      .processReturnDecision(returnId, { status, restock })
      .subscribe({
        next: () => {
          this.loadReturns();
          if (restock) {
            this.loadProducts();
            this.loadDashboard();
          }
          this.toastService.showSuccess(`Return updated to ${status}.`);
        },
        error: (err: Error) => this.toastService.showError(err.message),
      });
  }

  public loadCoupons(): void {
    this.couponsLoading.set(true);
    this.couponsError.set(null);
    this.adminService.listCoupons(this.couponPage(), this.pageSize).subscribe({
      next: (page) => {
        this.coupons.set(page.content);
        this.couponPage.set(page.pagination.page);
        this.couponTotalElements.set(page.pagination.totalElements);
        this.couponTotalPages.set(page.pagination.totalPages);
        this.couponsLoading.set(false);
      },
      error: (err: Error) => {
        this.couponsError.set(err.message || 'Coupons could not be loaded.');
        this.couponsLoading.set(false);
        this.toastService.showError(err.message);
      },
    });
  }

  public changeCouponPage(page: number): void {
    if (page < 0 || page >= this.couponTotalPages()) return;
    this.couponPage.set(page);
    this.loadCoupons();
  }

  public openNewCouponForm(): void {
    this.editingCouponId.set(null);
    this.couponForm = this.emptyCouponForm();
    this.showCouponForm.set(true);
  }

  /** Populates the coupon form with editable values from the selected coupon. */
  public openEditCouponForm(coupon: CouponDto): void {
    this.editingCouponId.set(coupon.id);
    this.couponForm = {
      code: coupon.code,
      description: coupon.description,
      discountType: coupon.discountType,
      discountValue: coupon.discountValue,
      maxDiscountAmount: coupon.maxDiscountAmount,
      minOrderSubtotal: coupon.minOrderSubtotal,
      usageLimit: coupon.usageLimit,
      validFrom: coupon.validFrom.slice(0, 16),
      validUntil: coupon.validUntil.slice(0, 16),
      active: coupon.active,
    };
    this.showCouponForm.set(true);
  }

  public saveCoupon(): void {
    const couponId = this.editingCouponId();
    const payload: CouponForm = {
      ...this.couponForm,
      validFrom: this.toIsoLocalDateTime(this.couponForm.validFrom),
      validUntil: this.toIsoLocalDateTime(this.couponForm.validUntil),
    };
    const saveRequest =
      couponId === null
        ? this.adminService.createCoupon(payload)
        : this.adminService.updateCoupon(couponId, payload);
    saveRequest.subscribe({
      next: () => {
        this.showCouponForm.set(false);
        this.editingCouponId.set(null);
        this.loadCoupons();
        this.toastService.showSuccess(
          couponId === null ? 'Coupon created.' : 'Coupon updated.',
        );
      },
      error: (err: Error) => this.toastService.showError(err.message),
    });
  }

  /** Closes the coupon form and clears its edit target. */
  public cancelCouponForm(): void {
    this.showCouponForm.set(false);
    this.editingCouponId.set(null);
  }

  public deactivateCoupon(couponId: number): void {
    this.requestConfirmation(
      'Deactivate coupon',
      'Customers will no longer be able to apply this coupon.',
      () => this.deactivateCouponNow(couponId),
      'Deactivate',
    );
  }

  private deactivateCouponNow(couponId: number): void {
    this.adminService.deactivateCoupon(couponId).subscribe({
      next: () => {
        this.loadCoupons();
        this.toastService.showInfo('Coupon deactivated.');
      },
      error: (err: Error) => this.toastService.showError(err.message),
    });
  }

  private emptyCouponForm(): CouponForm {
    const now = new Date();
    const nextMonth = new Date(now.getTime() + 30 * 24 * 60 * 60 * 1000);
    return {
      code: '',
      description: '',
      discountType: 'PERCENTAGE',
      discountValue: 10,
      maxDiscountAmount: 500,
      minOrderSubtotal: 500,
      usageLimit: 100,
      validFrom: this.toDateTimeLocalValue(now),
      validUntil: this.toDateTimeLocalValue(nextMonth),
      active: true,
    };
  }

  private toIsoLocalDateTime(value: string): string {
    return value.length === 16 ? `${value}:00` : value;
  }

  private toDateTimeLocalValue(date: Date): string {
    const pad = (value: number): string => String(value).padStart(2, '0');
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
  }

  /**
   * Opens the product form initialized for creating a new catalog SKU.
   */
  public openNewProductForm(): void {
    this.editingProductId.set(null);
    this.productForm = this.emptyProductForm();
    this.productGalleryUrls = [];
    this.productImageError.set(null);
    const firstCat = this.categories()[0];
    if (firstCat) {
      this.productForm = { ...this.productForm, categoryId: firstCat.id };
    }
    this.showProductForm.set(true);
  }

  /**
   * Loads full product details and opens the form in edit mode.
   *
   * @param productId - Product identifier to edit
   */
  public editProduct(productId: number): void {
    const prod = this.products().find((item) => item.id === productId);
    if (!prod) {
      this.toastService.showError(
        'Product is not in the current admin result page.',
      );
      return;
    }
    this.editingProductId.set(prod.id);
    this.productGalleryUrls = [...(prod.galleryUrls ?? [])];
    this.productImageError.set(null);
    this.productForm = {
      sku: prod.sku,
      title: prod.title,
      brand: prod.brand ?? '',
      description: prod.description,
      price: prod.price,
      mrp: prod.mrp,
      gstRatePercent: prod.gstRatePercent,
      hsnCode: prod.hsnCode ?? '',
      stockQuantity: prod.stockQuantity,
      categoryId: prod.category?.id ?? 1,
      imageUrl: prod.imageUrl ?? '',
      isPrimeEligible: prod.isPrimeEligible,
    };
    this.showProductForm.set(true);
  }

  /**
   * Creates or updates a catalog product depending on the current form mode.
   */
  public saveProduct(): void {
    const imageError = productImageError(this.productForm.imageUrl ?? '', this.productGalleryUrls);
    this.productImageError.set(imageError);
    if (imageError) return;
    const editId = this.editingProductId();
    if (editId !== null) {
      const updatePayload: ProductUpdateForm = {
        title: this.productForm.title,
        brand: this.productForm.brand || undefined,
        description: this.productForm.description,
        price: Number(this.productForm.price),
        mrp: Number(this.productForm.mrp),
        gstRatePercent: Number(this.productForm.gstRatePercent),
        hsnCode: this.productForm.hsnCode?.trim() ?? undefined,
        stockQuantity: Number(this.productForm.stockQuantity),
        categoryId: Number(this.productForm.categoryId),
        imageUrl: this.productForm.imageUrl || undefined,
        galleryUrls: [...this.productGalleryUrls],
        isPrimeEligible: this.productForm.isPrimeEligible,
      };
      this.adminService.updateProduct(editId, updatePayload).subscribe({
        next: () => {
          this.showProductForm.set(false);
          this.loadProducts();
          this.loadDashboard();
          this.toastService.showSuccess('Product updated.');
        },
        error: (err: Error) => this.toastService.showError(err.message),
      });
      return;
    }

    const createPayload: ProductCreateForm = {
      ...this.productForm,
      galleryUrls: [...this.productGalleryUrls],
      price: Number(this.productForm.price),
      mrp: Number(this.productForm.mrp),
      gstRatePercent: Number(this.productForm.gstRatePercent),
      hsnCode: this.productForm.hsnCode?.trim() || undefined,
      stockQuantity: Number(this.productForm.stockQuantity),
      categoryId: Number(this.productForm.categoryId),
    };
    this.adminService.createProduct(createPayload).subscribe({
      next: () => {
        this.showProductForm.set(false);
        this.loadProducts();
        this.loadDashboard();
        this.toastService.showSuccess('Product created.');
      },
      error: (err: Error) => this.toastService.showError(err.message),
    });
  }

  /**
   * Soft-deletes a catalog product and refreshes the product table and KPIs.
   *
   * @param productId - Product identifier to delete
   */
  public deleteProduct(productId: number): void {
    this.requestConfirmation(
      'Archive product',
      'This product will be removed from the active storefront catalog.',
      () => this.archiveProduct(productId),
      'Archive',
    );
  }

  private archiveProduct(productId: number): void {
    this.adminService.deleteProduct(productId).subscribe({
      next: () => {
        this.loadProducts();
        this.loadDashboard();
        this.toastService.showInfo('Product archived.');
      },
      error: (err: Error) => this.toastService.showError(err.message),
    });
  }

  /** Re-enables or archives a catalog item using the backend's active flag. */
  public setProductActive(productId: number, active: boolean): void {
    this.adminService.updateProduct(productId, { active }).subscribe({
      next: () => {
        this.loadProducts();
        this.loadDashboard();
        this.toastService.showSuccess(
          active ? 'Product restored.' : 'Product archived.',
        );
      },
      error: (err: Error) => this.toastService.showError(err.message),
    });
  }

  /**
   * Updates an order's fulfillment status from the admin orders table.
   *
   * @param orderId - Order identifier
   * @param status - Target order status
   */
  public updateOrderStatus(orderId: number, status: OrderStatus): void {
    if (status === 'CANCELLED') {
      this.requestConfirmation(
        'Cancel order',
        'This order will be cancelled.',
        () => this.applyOrderStatus(orderId, status),
        'Cancel order',
      );
      return;
    }
    this.applyOrderStatus(orderId, status);
  }

  private applyOrderStatus(orderId: number, status: OrderStatus): void {
    const draft = this.shipmentDraft(orderId);
    const payload =
      status === 'SHIPPED'
        ? {
            status,
            ...(draft.shippingCarrier.trim()
              ? { shippingCarrier: draft.shippingCarrier.trim() }
              : {}),
            ...(draft.trackingNumber.trim()
              ? { trackingNumber: draft.trackingNumber.trim() }
              : {}),
            ...(draft.trackingUrl.trim()
              ? { trackingUrl: draft.trackingUrl.trim() }
              : {}),
          }
        : { status };

    this.adminService.updateOrderStatus(orderId, payload).subscribe({
      next: () => {
        if (status === 'SHIPPED') {
          this.shipmentDrafts.update((current) => {
            const next = { ...current };
            delete next[orderId];
            return next;
          });
        }
        this.loadOrders();
        this.loadDashboard();
        this.toastService.showSuccess(`Order status updated to ${status}.`);
      },
      error: (err: Error) => this.toastService.showError(err.message),
    });
  }

  public shipmentDraft(orderId: number): {
    readonly shippingCarrier: string;
    readonly trackingNumber: string;
    readonly trackingUrl: string;
  } {
    return (
      this.shipmentDrafts()[orderId] ?? {
        shippingCarrier: '',
        trackingNumber: '',
        trackingUrl: '',
      }
    );
  }

  public setShipmentDraftField(
    orderId: number,
    field: 'shippingCarrier' | 'trackingNumber' | 'trackingUrl',
    value: string,
  ): void {
    this.shipmentDrafts.update((current) => {
      const existing = current[orderId] ?? {
        shippingCarrier: '',
        trackingNumber: '',
        trackingUrl: '',
      };
      return { ...current, [orderId]: { ...existing, [field]: value } };
    });
  }

  public needsCodCollection(order: OrderSummaryDto): boolean {
    return (
      order.status === 'DELIVERED' &&
      order.paymentMethod === 'COD' &&
      order.paymentStatus === 'COLLECTION_PENDING'
    );
  }

  public isCurrentAdmin(userId: number): boolean {
    return this.authService.currentUser()?.id === userId;
  }

  public codCollectionReference(orderId: number): string {
    return this.codCollectionReferences()[orderId] ?? '';
  }

  public setCodCollectionReference(
    orderId: number,
    reference: string,
  ): void {
    this.codCollectionReferences.update((current) => ({
      ...current,
      [orderId]: reference,
    }));
  }

  /** Records cash received for a delivered COD order; actor identity comes from the authenticated API session. */
  public recordCodCollection(orderId: number): void {
    const reference = this.codCollectionReference(orderId).trim();
    this.adminService
      .recordCodCollection(orderId, reference ? { reference } : {})
      .subscribe({
        next: (collection) => {
          this.codCollectionReferences.update((current) => {
            const next = { ...current };
            delete next[orderId];
            return next;
          });
          this.loadOrders();
          this.loadDashboard();
          this.toastService.showSuccess(
            `COD collection recorded for ${collection.orderNumber}${collection.reference ? ` (${collection.reference})` : ''}.`,
          );
        },
        error: (err: Error) => this.toastService.showError(err.message),
      });
  }

  /** Updates a user's role or enabled state; server-side last-admin and authorization checks remain authoritative. */
  public updateUser(
    userId: number,
    update: { role?: UserRole; enabled?: boolean },
  ): void {
    const change =
      update.enabled === false
        ? 'Disable this account'
        : update.role
          ? 'Change account role'
          : null;
    if (change) {
      this.requestConfirmation(
        change,
        'This account access change takes effect after confirmation.',
        () => this.updateUserNow(userId, update),
        'Continue',
      );
      return;
    }
    this.updateUserNow(userId, update);
  }

  private updateUserNow(
    userId: number,
    update: { role?: UserRole; enabled?: boolean },
  ): void {
    this.adminService.updateUserRole(userId, update).subscribe({
      next: () => {
        this.loadUsers();
        this.loadDashboard();
        this.toastService.showSuccess('User account updated.');
      },
      error: (err: Error) => this.toastService.showError(err.message),
    });
  }

  /**
   * Reloads the admin orders table using the active status filter.
   */
  public loadOrders(): void {
    const status =
      this.orderStatusFilter === '' ? undefined : this.orderStatusFilter;
    this.ordersLoading.set(true);
    this.ordersError.set(null);
    this.adminService
      .listOrders(status, this.orderPage(), this.pageSize)
      .subscribe({
        next: (page) => {
          this.orders.set(page.content);
          this.orderPage.set(page.pagination.page);
          this.orderTotalElements.set(page.pagination.totalElements);
          this.orderTotalPages.set(page.pagination.totalPages);
          this.ordersLoading.set(false);
        },
        error: (err: Error) => {
          this.ordersError.set(err.message || 'Orders could not be loaded.');
          this.ordersLoading.set(false);
          this.toastService.showError(err.message);
        },
      });
  }

  public changeOrderPage(page: number): void {
    if (page < 0 || page >= this.orderTotalPages()) return;
    this.orderPage.set(page);
    this.loadOrders();
  }

  public openSection(section: 'products' | 'orders' | 'users'): void {
    this.navigateSection(section);
  }

  public onTabKeydown(
    event: KeyboardEvent,
    current:
      | 'overview'
      | 'products'
      | 'inventory-audit'
      | 'categories'
      | 'coupons'
      | 'orders'
      | 'returns'
      | 'reviews'
      | 'tickets'
      | 'users',
  ): void {
    const order = [
      'overview',
      'products',
      'inventory-audit',
      'categories',
      'coupons',
      'orders',
      'returns',
      'reviews',
      'tickets',
      'users',
    ] as const;
    const currentIndex = order.indexOf(current);
    let nextIndex = currentIndex;
    if (event.key === 'ArrowDown' || event.key === 'ArrowRight')
      nextIndex = (currentIndex + 1) % order.length;
    else if (event.key === 'ArrowUp' || event.key === 'ArrowLeft')
      nextIndex = (currentIndex - 1 + order.length) % order.length;
    else if (event.key === 'Home') nextIndex = 0;
    else if (event.key === 'End') nextIndex = order.length - 1;
    else return;

    event.preventDefault();
    const next = order[nextIndex];
    document
      .getElementById(`admin-tab-${next}`)
      ?.focus({ preventScroll: true });
    this.navigateSection(next);
  }

  public openOverview(): void {
    this.navigateSection('overview');
  }

  public refreshOverview(): void {
    this.loadDashboard();
    this.loadOrders();
    this.loadProducts();
  }

  public loadUsers(): void {
    this.usersLoading.set(true);
    this.usersError.set(null);
    this.adminService.listUsers(this.userPage(), this.pageSize).subscribe({
      next: (page) => {
        this.users.set(page.content);
        this.userPage.set(page.pagination.page);
        this.userTotalElements.set(page.pagination.totalElements);
        this.userTotalPages.set(page.pagination.totalPages);
        this.usersLoading.set(false);
      },
      error: (err: Error) => {
        this.usersError.set(
          err.message || 'User accounts could not be loaded.',
        );
        this.usersLoading.set(false);
        this.toastService.showError(err.message);
      },
    });
  }

  public changeUserPage(page: number): void {
    if (page < 0 || page >= this.userTotalPages()) return;
    this.userPage.set(page);
    this.loadUsers();
  }

  /** Switches to the inventory audit ledger tab and loads recorded stock adjustments. */
  public openInventoryAuditTab(): void {
    this.navigateSection('inventory-audit');
  }

  public openInventoryAdjustmentForm(): void {
    this.showInventoryAdjustmentForm.set(true);
  }

  /** Reloads inventory adjustment audit entries using the active product filter. */
  public loadInventoryAdjustments(): void {
    const productId =
      this.inventoryProductFilter === ''
        ? undefined
        : Number(this.inventoryProductFilter);
    this.inventoryAdjustmentsLoading.set(true);
    this.inventoryAdjustmentsError.set(null);
    this.adminService
      .listInventoryAdjustments(productId, this.inventoryPage(), this.pageSize)
      .subscribe({
        next: (page) => {
          this.inventoryAdjustments.set(page.content);
          this.inventoryPage.set(page.pagination.page);
          this.inventoryTotalElements.set(page.pagination.totalElements);
          this.inventoryTotalPages.set(page.pagination.totalPages);
          this.inventoryAdjustmentsLoading.set(false);
        },
        error: (err: Error) => {
          this.inventoryAdjustmentsError.set(
            err.message || 'Inventory audit entries could not be loaded.',
          );
          this.inventoryAdjustmentsLoading.set(false);
          this.toastService.showError(err.message);
        },
      });
  }

  public changeInventoryPage(page: number): void {
    if (page < 0 || page >= this.inventoryTotalPages()) return;
    this.inventoryPage.set(page);
    this.loadInventoryAdjustments();
  }

  public updateInventoryFilter(productId: number | string): void {
    this.inventoryProductFilter = productId === '' ? '' : Number(productId);
    this.inventoryPage.set(0);
    this.loadInventoryAdjustments();
  }

  /** Submits a reason-coded inventory stock adjustment for the selected product. */
  public submitInventoryAdjustment(): void {
    const productId = this.adjustmentProductId;
    if (productId === null) {
      this.toastService.showError('Select a product to adjust stock.');
      return;
    }
    if (!Number.isInteger(this.adjustmentDelta) || this.adjustmentDelta === 0) {
      this.toastService.showError(
        'Quantity delta must be a non-zero whole number.',
      );
      return;
    }
    const note = this.adjustmentNote.trim();
    this.adminService
      .adjustInventory(productId, {
        reasonCode: this.adjustmentReasonCode,
        quantityDelta: this.adjustmentDelta,
        note: note ? note : undefined,
      })
      .subscribe({
        next: (entry) => {
          this.showInventoryAdjustmentForm.set(false);
          this.adjustmentNote = '';
          this.loadInventoryAdjustments();
          this.loadProducts();
          this.loadDashboard();
          this.toastService.showSuccess(
            `Stock updated for ${entry.sku}: ${entry.previousQuantity} -> ${entry.newQuantity}.`,
          );
        },
        error: (err: Error) => this.toastService.showError(err.message),
      });
  }

  /** Switches to the review moderation tab and loads customer reviews. */
  public openReviewsTab(): void {
    this.navigateSection('reviews');
  }

  /** Reloads customer reviews for administrative moderation. */
  public loadAdminReviews(): void {
    const hidden =
      this.reviewHiddenFilter === 'all'
        ? undefined
        : this.reviewHiddenFilter === 'hidden';
    this.adminReviewsLoading.set(true);
    this.adminReviewsError.set(null);
    this.adminService
      .listAdminReviews(hidden, this.reviewPage(), this.pageSize)
      .subscribe({
        next: (page) => {
          this.adminReviews.set(page.content);
          this.reviewPage.set(page.pagination.page);
          this.reviewTotalElements.set(page.pagination.totalElements);
          this.reviewTotalPages.set(page.pagination.totalPages);
          this.adminReviewsLoading.set(false);
        },
        error: (err: Error) => {
          this.adminReviewsError.set(
            err.message || 'Customer reviews could not be loaded.',
          );
          this.adminReviewsLoading.set(false);
          this.toastService.showError(err.message);
        },
      });
  }

  public changeReviewPage(page: number): void {
    if (page < 0 || page >= this.reviewTotalPages()) return;
    this.reviewPage.set(page);
    this.loadAdminReviews();
  }

  public updateReviewFilter(filter: 'all' | 'visible' | 'hidden'): void {
    this.reviewHiddenFilter = filter;
    this.reviewPage.set(0);
    this.loadAdminReviews();
  }

  /** Reads the draft moderation reason for a given review row. */
  public reviewModerationReason(reviewId: number): string {
    return this.reviewModerationReasons()[reviewId] ?? '';
  }

  /** Updates the draft moderation reason for a given review row. */
  public setReviewModerationReason(reviewId: number, value: string): void {
    this.reviewModerationReasons.update((current) => ({
      ...current,
      [reviewId]: value,
    }));
  }

  /** Hides or restores a customer review and refreshes the moderation table. */
  public moderateReview(reviewId: number, hide: boolean): void {
    const reason = this.reviewModerationReason(reviewId).trim();
    if (hide && !reason) {
      this.toastService.showError(
        'Enter a moderation reason before hiding a review.',
      );
      return;
    }
    if (hide) {
      this.requestConfirmation(
        'Hide review',
        'The review will no longer appear on the storefront.',
        () => this.moderateReviewNow(reviewId, true, reason),
        'Hide review',
      );
      return;
    }
    this.moderateReviewNow(reviewId, false, reason);
  }

  private moderateReviewNow(
    reviewId: number,
    hide: boolean,
    reason: string,
  ): void {
    this.adminService
      .moderateReview(reviewId, {
        hidden: hide,
        moderationReason: hide ? reason : undefined,
      })
      .subscribe({
        next: () => {
          if (hide) {
            this.reviewModerationReasons.update((current) => {
              const next = { ...current };
              delete next[reviewId];
              return next;
            });
          }
          this.loadAdminReviews();
          this.loadProducts();
          this.toastService.showSuccess(
            hide
              ? 'Review hidden from storefront.'
              : 'Review restored to storefront.',
          );
        },
        error: (err: Error) => this.toastService.showError(err.message),
      });
  }

  /** Switches to the support tickets triage tab and loads customer tickets. */
  public openTicketsTab(): void {
    this.navigateSection('tickets');
  }

  /** Reloads customer support tickets using active status and priority filters. */
  public loadAdminTickets(): void {
    const status =
      this.ticketStatusFilter === '' ? undefined : this.ticketStatusFilter;
    const priority =
      this.ticketPriorityFilter === '' ? undefined : this.ticketPriorityFilter;
    this.adminTicketsLoading.set(true);
    this.adminTicketsError.set(null);
    this.adminService
      .listAdminTickets(status, priority, this.ticketPage(), this.pageSize)
      .subscribe({
        next: (page) => {
          this.adminTickets.set(page.content);
          this.ticketPage.set(page.pagination.page);
          this.ticketTotalElements.set(page.pagination.totalElements);
          this.ticketTotalPages.set(page.pagination.totalPages);
          this.adminTicketsLoading.set(false);
        },
        error: (err: Error) => {
          this.adminTicketsError.set(
            err.message || 'Support tickets could not be loaded.',
          );
          this.adminTicketsLoading.set(false);
          this.toastService.showError(err.message);
        },
      });
  }

  public changeTicketPage(page: number): void {
    if (page < 0 || page >= this.ticketTotalPages()) return;
    this.ticketPage.set(page);
    this.loadAdminTickets();
  }

  public updateTicketStatusFilter(status: SupportTicketStatus | ''): void {
    this.ticketStatusFilter = status;
    this.ticketPage.set(0);
    this.loadAdminTickets();
  }

  public updateTicketPriorityFilter(
    priority: SupportTicketPriority | '',
  ): void {
    this.ticketPriorityFilter = priority;
    this.ticketPage.set(0);
    this.loadAdminTickets();
  }

  /** Loads a support ticket's full conversation thread for administrative review. */
  public selectAdminTicket(ticketId: number): void {
    this.selectedAdminTicketId.set(ticketId);
    this.selectedAdminTicket.set(null);
    this.selectedAdminTicketError.set(null);
    this.selectedAdminTicketLoading.set(true);
    this.adminTicketReply = '';
    this.adminService.getAdminTicket(ticketId).subscribe({
      next: (ticket) => {
        if (this.selectedAdminTicketId() !== ticketId) return;
        this.selectedAdminTicket.set(ticket);
        this.selectedAdminTicketLoading.set(false);
        this.adminTicketStatusDraft = ticket.status;
        this.adminTicketResolutionNote = ticket.resolutionNote ?? '';
      },
      error: (err: Error) => {
        if (this.selectedAdminTicketId() !== ticketId) return;
        this.selectedAdminTicketError.set(
          err.message || 'Ticket details could not be loaded.',
        );
        this.selectedAdminTicketLoading.set(false);
        this.toastService.showError(err.message);
      },
    });
  }

  public retrySelectedAdminTicket(): void {
    const ticketId = this.selectedAdminTicketId();
    if (ticketId !== null) this.selectAdminTicket(ticketId);
  }

  /** Posts an administrative reply on the selected support ticket. */
  public submitAdminTicketReply(ticketId: number): void {
    const message = this.adminTicketReply.trim();
    if (!message) {
      this.toastService.showError('Enter a reply message.');
      return;
    }
    this.adminService.replyAsAdmin(ticketId, { message }).subscribe({
      next: (updated) => {
        this.adminTicketReply = '';
        this.selectedAdminTicket.set(updated);
        this.adminTicketStatusDraft = updated.status;
        this.loadAdminTickets();
        this.toastService.showSuccess(
          `Reply posted to ${updated.ticketNumber}.`,
        );
      },
      error: (err: Error) => this.toastService.showError(err.message),
    });
  }

  /** Updates the selected support ticket's status and resolution note. */
  public updateAdminTicket(ticketId: number): void {
    const note = this.adminTicketResolutionNote.trim();
    this.adminService
      .updateTicketAsAdmin(ticketId, {
        status: this.adminTicketStatusDraft,
        resolutionNote: note ? note : undefined,
      })
      .subscribe({
        next: (updated) => {
          this.selectedAdminTicket.set(updated);
          this.loadAdminTickets();
          this.toastService.showSuccess(
            `Ticket ${updated.ticketNumber} updated to ${updated.status}.`,
          );
        },
        error: (err: Error) => this.toastService.showError(err.message),
      });
  }

  private loadDashboard(): void {
    this.dashboardLoading.set(true);
    this.dashboardError.set(null);
    this.adminService.getDashboard().subscribe({
      next: (data) => {
        this.dashboard.set(data);
        this.dashboardLoading.set(false);
      },
      error: (err: Error) => {
        this.dashboardError.set(
          err.message || 'Business overview could not be loaded.',
        );
        this.dashboardLoading.set(false);
        this.toastService.showError(err.message);
      },
    });
    this.loadAnalytics();
  }

  /** Loads bounded server aggregates; conversion remains unavailable until sessions are tracked. */
  public loadAnalytics(): void {
    const range = this.analyticsRange();
    this.analyticsLoading.set(true);
    this.analyticsError.set(null);
    this.adminService.getDashboardAnalytics(range).subscribe({
      next: (data) => {
        this.analytics.set(data);
        this.analyticsLoading.set(false);
      },
      error: (err: Error) => {
        this.analyticsError.set(
          err.message || 'Period analytics could not be loaded.',
        );
        this.analyticsLoading.set(false);
      },
    });
  }

  public setAnalyticsRange(range: '7d' | '30d' | '12m'): void {
    if (range === this.analyticsRange()) return;
    this.analyticsRange.set(range);
    this.loadAnalytics();
  }

  /** Returns a bounded visual height without changing source analytics values. */
  public revenueBarHeight(
    capturedRevenue: number,
    series: readonly { readonly capturedRevenue: number }[],
  ): number {
    const maxRevenue = Math.max(
      0,
      ...series.map((point) => point.capturedRevenue),
    );
    if (maxRevenue <= 0 || !Number.isFinite(capturedRevenue)) return 0;
    return Math.min(100, Math.max(0, (capturedRevenue / maxRevenue) * 100));
  }

  public revenueBarX(index: number, count: number): number {
    return index * (1000 / count) + 6;
  }

  public revenueBarWidth(count: number): number {
    return Math.max(4, 1000 / count - 12);
  }

  public chartGridColumns(count: number): string {
    return `repeat(${count}, minmax(0, 1fr))`;
  }

  public revenueChartLabel(count: number): string {
    return `Captured revenue across ${count} periods`;
  }

  private loadCategories(): void {
    this.productService.listCategories().subscribe({
      next: (cats) => this.categories.set(cats),
      error: () => undefined,
    });
  }

  public loadProducts(): void {
    const active =
      this.productActiveFilter === 'all'
        ? undefined
        : this.productActiveFilter === 'active';
    this.productsLoading.set(true);
    this.productsError.set(null);
    this.adminService
      .listProducts(active, this.productPage(), this.pageSize)
      .subscribe({
        next: (page) => {
          this.products.set(page.content);
          this.productPage.set(page.pagination.page);
          this.productTotalElements.set(page.pagination.totalElements);
          this.productTotalPages.set(page.pagination.totalPages);
          this.productsLoading.set(false);
        },
        error: (err: Error) => {
          this.productsError.set(
            err.message || 'Products could not be loaded.',
          );
          this.productsLoading.set(false);
          this.toastService.showError(err.message);
        },
      });
  }

  public changeProductPage(page: number): void {
    if (page < 0 || page >= this.productTotalPages()) return;
    this.productPage.set(page);
    this.loadProducts();
  }

  public updateProductFilter(filter: 'all' | 'active' | 'archived'): void {
    this.productActiveFilter = filter;
    this.productPage.set(0);
    this.loadProducts();
  }

  public updateOrderFilter(status: OrderStatus | ''): void {
    this.orderStatusFilter = status;
    this.orderPage.set(0);
    this.loadOrders();
  }

  public openOrderDrawer(orderId: number): void {
    this.selectedOrderId.set(orderId);
  }

  public closeOrderDrawer(): void {
    this.selectedOrderId.set(null);
  }

  public selectedOrder(): OrderSummaryDto | null {
    return (
      this.orders().find((order) => order.id === this.selectedOrderId()) ?? null
    );
  }

  private emptyProductForm(): ProductCreateForm {
    return {
      sku: '',
      title: '',
      brand: '',
      description: '',
      price: undefined as unknown as number,
      mrp: undefined as unknown as number,
      gstRatePercent: 18,
      hsnCode: '',
      stockQuantity: 10,
      categoryId: 1,
      imageUrl: '',
      isPrimeEligible: true,
    };
  }
}
