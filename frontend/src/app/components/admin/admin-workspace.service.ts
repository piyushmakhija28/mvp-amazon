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
  protected readonly confirmation = signal<{
    readonly heading: string;
    readonly detail: string;
    readonly confirmLabel: string;
    readonly action: () => void;
  } | null>(null);
  protected readonly adminSearch = signal('');

  protected setAdminSearch(value: string): void {
    this.adminSearch.set(value);
  }

  protected filterAdminRows<T>(rows: readonly T[]): readonly T[] {
    const query = this.adminSearch().trim().toLocaleLowerCase();
    if (!query) return rows;
    return rows.filter((row) =>
      JSON.stringify(row).toLocaleLowerCase().includes(query),
    );
  }

  protected requestConfirmation(
    heading: string,
    detail: string,
    action: () => void,
    confirmLabel = 'Confirm',
  ): void {
    this.confirmation.set({ heading, detail, action, confirmLabel });
  }

  protected cancelConfirmation(): void {
    this.confirmation.set(null);
  }

  protected acceptConfirmation(): void {
    const pending = this.confirmation();
    this.confirmation.set(null);
    pending?.action();
  }

  protected readonly dashboard = signal<AdminDashboardDto | null>(null);
  protected readonly analytics = signal<AdminDashboardAnalyticsDto | null>(
    null,
  );
  protected readonly analyticsLoading = signal(false);
  protected readonly analyticsError = signal<string | null>(null);
  protected readonly analyticsRange = signal<'7d' | '30d' | '12m'>('30d');
  protected readonly products = signal<readonly ProductDto[]>([]);
  protected readonly categories = signal<readonly CategoryDto[]>([]);
  protected readonly orders = signal<readonly OrderSummaryDto[]>([]);
  protected readonly users = signal<readonly UserSummaryDto[]>([]);
  protected readonly dashboardLoading = signal(false);
  protected readonly dashboardError = signal<string | null>(null);
  protected readonly productsLoading = signal(false);
  protected readonly productsError = signal<string | null>(null);
  protected readonly ordersLoading = signal(false);
  protected readonly ordersError = signal<string | null>(null);
  protected readonly usersLoading = signal(false);
  protected readonly usersError = signal<string | null>(null);
  protected readonly productPage = signal(0);
  protected readonly productTotalElements = signal(0);
  protected readonly productTotalPages = signal(0);
  protected readonly orderPage = signal(0);
  protected readonly orderTotalElements = signal(0);
  protected readonly orderTotalPages = signal(0);
  protected readonly selectedOrderId = signal<number | null>(null);
  protected readonly userPage = signal(0);
  protected readonly userTotalElements = signal(0);
  protected readonly userTotalPages = signal(0);
  protected readonly codCollectionReferences = signal<
    Readonly<Record<number, string>>
  >({});
  protected readonly shipmentDrafts = signal<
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
  protected readonly pageSize = 50;
  protected readonly activeTab = signal<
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
  protected readonly mobileSidebarOpen = signal(false);
  protected readonly mobileSidebarViewport = signal(
    typeof window !== 'undefined' && window.innerWidth <= 820,
  );
  protected readonly adminCategories = signal<readonly CategoryDto[]>([]);
  protected readonly categoriesLoading = signal(false);
  protected readonly categoriesError = signal<string | null>(null);
  protected readonly showCategoryForm = signal(false);
  protected readonly editingCategoryId = signal<number | null>(null);
  protected categoryForm: CategoryForm = {
    name: '',
    slug: '',
    description: '',
    displayOrder: 0,
    active: true,
  };

  protected readonly coupons = signal<readonly CouponDto[]>([]);
  protected readonly couponsLoading = signal(false);
  protected readonly couponsError = signal<string | null>(null);
  protected readonly couponPage = signal(0);
  protected readonly couponTotalElements = signal(0);
  protected readonly couponTotalPages = signal(0);
  protected readonly showCouponForm = signal(false);
  protected readonly editingCouponId = signal<number | null>(null);
  protected couponForm: CouponForm = this.emptyCouponForm();

  protected readonly returns = signal<readonly ReturnRequestDto[]>([]);
  protected readonly returnsLoading = signal(false);
  protected readonly returnsError = signal<string | null>(null);
  protected readonly returnPage = signal(0);
  protected readonly returnTotalElements = signal(0);
  protected readonly returnTotalPages = signal(0);
  protected returnStatusFilter: ReturnStatus | '' = '';

  protected readonly inventoryAdjustments = signal<
    readonly InventoryAdjustmentDto[]
  >([]);
  protected readonly inventoryAdjustmentsLoading = signal(false);
  protected readonly inventoryAdjustmentsError = signal<string | null>(null);
  protected readonly inventoryPage = signal(0);
  protected readonly inventoryTotalElements = signal(0);
  protected readonly inventoryTotalPages = signal(0);
  protected inventoryProductFilter: number | '' = '';
  protected adjustmentProductId: number | null = null;
  protected adjustmentReasonCode: InventoryAdjustmentReason = 'RESTOCK';
  protected adjustmentDelta = 1;
  protected adjustmentNote = '';
  protected readonly showInventoryAdjustmentForm = signal(false);
  protected readonly adjustmentReasonCodes: readonly InventoryAdjustmentReason[] =
    ['RESTOCK', 'DAMAGED', 'SHRINKAGE', 'RETURN_RESTOCK', 'CORRECTION'];

  protected readonly adminReviews = signal<readonly AdminReviewDto[]>([]);
  protected readonly adminReviewsLoading = signal(false);
  protected readonly adminReviewsError = signal<string | null>(null);
  protected readonly reviewPage = signal(0);
  protected readonly reviewTotalElements = signal(0);
  protected readonly reviewTotalPages = signal(0);
  protected reviewHiddenFilter: 'all' | 'visible' | 'hidden' = 'all';
  protected readonly reviewModerationReasons = signal<
    Readonly<Record<number, string>>
  >({});

  protected readonly adminTickets = signal<readonly SupportTicketDto[]>([]);
  protected readonly adminTicketsLoading = signal(false);
  protected readonly adminTicketsError = signal<string | null>(null);
  protected readonly ticketPage = signal(0);
  protected readonly ticketTotalElements = signal(0);
  protected readonly ticketTotalPages = signal(0);
  protected readonly selectedAdminTicketLoading = signal(false);
  protected readonly selectedAdminTicketError = signal<string | null>(null);
  protected readonly selectedAdminTicketId = signal<number | null>(null);
  protected readonly selectedAdminTicket = signal<SupportTicketDto | null>(
    null,
  );
  protected ticketStatusFilter: SupportTicketStatus | '' = '';
  protected ticketPriorityFilter: SupportTicketPriority | '' = '';
  protected adminTicketReply = '';
  protected adminTicketStatusDraft: SupportTicketStatus = 'IN_PROGRESS';
  protected adminTicketResolutionNote = '';
  protected readonly showProductForm = signal<boolean>(false);
  protected productActiveFilter: 'all' | 'active' | 'archived' = 'all';
  protected readonly editingProductId = signal<number | null>(null);

  protected orderStatusFilter: OrderStatus | '' = '';
  protected readonly orderStatuses: readonly OrderStatus[] = [
    'PLACED',
    'PAYMENT_PENDING',
    'PAID',
    'CONFIRMED',
    'SHIPPED',
    'DELIVERED',
    'CANCELLED',
  ];

  /** Restricts the editor to transitions accepted by the backend state machine. */
  protected orderStatusOptions(current: OrderStatus): readonly OrderStatus[] {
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

  protected productForm: ProductCreateForm = this.emptyProductForm();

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

  protected sectionTitle(): string {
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

  protected statusTone(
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
  protected inclusivePeriodEnd(exclusiveDate: string): Date {
    const [year, month, day] = exclusiveDate
      .slice(0, 10)
      .split('-')
      .map(Number);
    return new Date(Date.UTC(year, month - 1, day - 1, 12));
  }

  protected navigateSection(section: AdminSection): void {
    const slug = this.slugForSection(section);
    const destination = slug ? ['/admin', slug] : ['/admin'];
    this.activeTab.set(section);
    this.mobileSidebarOpen.set(false);
    const targetUrl = slug ? `/admin/${slug}` : '/admin';
    const alreadyThere = this.router.url === targetUrl;
    void this.router.navigate(destination);
    if (alreadyThere) this.activateSection(section);
  }

  protected toggleMobileSidebar(): void {
    this.mobileSidebarOpen.update((open) => !open);
  }
  protected closeMobileSidebar(): void {
    this.mobileSidebarOpen.set(false);
  }
  protected updateMobileSidebarViewport(): void {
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

  protected openCategoriesTab(): void {
    this.navigateSection('categories');
  }

  protected loadAdminCategories(): void {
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

  protected openNewCategoryForm(): void {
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

  protected editCategory(category: CategoryDto): void {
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

  protected saveCategory(): void {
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

  protected archiveOrDeleteCategory(categoryId: number): void {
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

  protected openCouponsTab(): void {
    this.navigateSection('coupons');
  }

  protected openReturnsTab(): void {
    this.navigateSection('returns');
  }

  protected loadReturns(): void {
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

  protected changeReturnPage(page: number): void {
    if (page < 0 || page >= this.returnTotalPages()) return;
    this.returnPage.set(page);
    this.loadReturns();
  }

  protected updateReturnFilter(status: ReturnStatus | ''): void {
    this.returnStatusFilter = status;
    this.returnPage.set(0);
    this.loadReturns();
  }

  protected processReturn(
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

  protected loadCoupons(): void {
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

  protected changeCouponPage(page: number): void {
    if (page < 0 || page >= this.couponTotalPages()) return;
    this.couponPage.set(page);
    this.loadCoupons();
  }

  protected openNewCouponForm(): void {
    this.editingCouponId.set(null);
    this.couponForm = this.emptyCouponForm();
    this.showCouponForm.set(true);
  }

  /** Populates the coupon form with editable values from the selected coupon. */
  protected openEditCouponForm(coupon: CouponDto): void {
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

  protected saveCoupon(): void {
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
  protected cancelCouponForm(): void {
    this.showCouponForm.set(false);
    this.editingCouponId.set(null);
  }

  protected deactivateCoupon(couponId: number): void {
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
  protected openNewProductForm(): void {
    this.editingProductId.set(null);
    this.productForm = this.emptyProductForm();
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
  protected editProduct(productId: number): void {
    const prod = this.products().find((item) => item.id === productId);
    if (!prod) {
      this.toastService.showError(
        'Product is not in the current admin result page.',
      );
      return;
    }
    this.editingProductId.set(prod.id);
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
  protected saveProduct(): void {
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
  protected deleteProduct(productId: number): void {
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
  protected setProductActive(productId: number, active: boolean): void {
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
  protected updateOrderStatus(orderId: number, status: OrderStatus): void {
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

  protected shipmentDraft(orderId: number): {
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

  protected setShipmentDraftField(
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

  protected needsCodCollection(order: OrderSummaryDto): boolean {
    return (
      order.status === 'DELIVERED' &&
      order.paymentMethod === 'COD' &&
      order.paymentStatus === 'COLLECTION_PENDING'
    );
  }

  protected isCurrentAdmin(userId: number): boolean {
    return this.authService.currentUser()?.id === userId;
  }

  protected codCollectionReference(orderId: number): string {
    return this.codCollectionReferences()[orderId] ?? '';
  }

  protected setCodCollectionReference(
    orderId: number,
    reference: string,
  ): void {
    this.codCollectionReferences.update((current) => ({
      ...current,
      [orderId]: reference,
    }));
  }

  /** Records cash received for a delivered COD order; actor identity comes from the authenticated API session. */
  protected recordCodCollection(orderId: number): void {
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
  protected updateUser(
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
  protected loadOrders(): void {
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

  protected changeOrderPage(page: number): void {
    if (page < 0 || page >= this.orderTotalPages()) return;
    this.orderPage.set(page);
    this.loadOrders();
  }

  protected openSection(section: 'products' | 'orders' | 'users'): void {
    this.navigateSection(section);
  }

  protected onTabKeydown(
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

  protected openOverview(): void {
    this.navigateSection('overview');
  }

  protected refreshOverview(): void {
    this.loadDashboard();
    this.loadOrders();
    this.loadProducts();
  }

  protected loadUsers(): void {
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

  protected changeUserPage(page: number): void {
    if (page < 0 || page >= this.userTotalPages()) return;
    this.userPage.set(page);
    this.loadUsers();
  }

  /** Switches to the inventory audit ledger tab and loads recorded stock adjustments. */
  protected openInventoryAuditTab(): void {
    this.navigateSection('inventory-audit');
  }

  protected openInventoryAdjustmentForm(): void {
    this.showInventoryAdjustmentForm.set(true);
  }

  /** Reloads inventory adjustment audit entries using the active product filter. */
  protected loadInventoryAdjustments(): void {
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

  protected changeInventoryPage(page: number): void {
    if (page < 0 || page >= this.inventoryTotalPages()) return;
    this.inventoryPage.set(page);
    this.loadInventoryAdjustments();
  }

  protected updateInventoryFilter(productId: number | string): void {
    this.inventoryProductFilter = productId === '' ? '' : Number(productId);
    this.inventoryPage.set(0);
    this.loadInventoryAdjustments();
  }

  /** Submits a reason-coded inventory stock adjustment for the selected product. */
  protected submitInventoryAdjustment(): void {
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
  protected openReviewsTab(): void {
    this.navigateSection('reviews');
  }

  /** Reloads customer reviews for administrative moderation. */
  protected loadAdminReviews(): void {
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

  protected changeReviewPage(page: number): void {
    if (page < 0 || page >= this.reviewTotalPages()) return;
    this.reviewPage.set(page);
    this.loadAdminReviews();
  }

  protected updateReviewFilter(filter: 'all' | 'visible' | 'hidden'): void {
    this.reviewHiddenFilter = filter;
    this.reviewPage.set(0);
    this.loadAdminReviews();
  }

  /** Reads the draft moderation reason for a given review row. */
  protected reviewModerationReason(reviewId: number): string {
    return this.reviewModerationReasons()[reviewId] ?? '';
  }

  /** Updates the draft moderation reason for a given review row. */
  protected setReviewModerationReason(reviewId: number, value: string): void {
    this.reviewModerationReasons.update((current) => ({
      ...current,
      [reviewId]: value,
    }));
  }

  /** Hides or restores a customer review and refreshes the moderation table. */
  protected moderateReview(reviewId: number, hide: boolean): void {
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
  protected openTicketsTab(): void {
    this.navigateSection('tickets');
  }

  /** Reloads customer support tickets using active status and priority filters. */
  protected loadAdminTickets(): void {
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

  protected changeTicketPage(page: number): void {
    if (page < 0 || page >= this.ticketTotalPages()) return;
    this.ticketPage.set(page);
    this.loadAdminTickets();
  }

  protected updateTicketStatusFilter(status: SupportTicketStatus | ''): void {
    this.ticketStatusFilter = status;
    this.ticketPage.set(0);
    this.loadAdminTickets();
  }

  protected updateTicketPriorityFilter(
    priority: SupportTicketPriority | '',
  ): void {
    this.ticketPriorityFilter = priority;
    this.ticketPage.set(0);
    this.loadAdminTickets();
  }

  /** Loads a support ticket's full conversation thread for administrative review. */
  protected selectAdminTicket(ticketId: number): void {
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

  protected retrySelectedAdminTicket(): void {
    const ticketId = this.selectedAdminTicketId();
    if (ticketId !== null) this.selectAdminTicket(ticketId);
  }

  /** Posts an administrative reply on the selected support ticket. */
  protected submitAdminTicketReply(ticketId: number): void {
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
  protected updateAdminTicket(ticketId: number): void {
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
  protected loadAnalytics(): void {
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

  protected setAnalyticsRange(range: '7d' | '30d' | '12m'): void {
    if (range === this.analyticsRange()) return;
    this.analyticsRange.set(range);
    this.loadAnalytics();
  }

  /** Returns a bounded visual height without changing source analytics values. */
  protected revenueBarHeight(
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

  protected revenueBarX(index: number, count: number): number {
    return index * (1000 / count) + 6;
  }

  protected revenueBarWidth(count: number): number {
    return Math.max(4, 1000 / count - 12);
  }

  protected chartGridColumns(count: number): string {
    return `repeat(${count}, minmax(0, 1fr))`;
  }

  protected revenueChartLabel(count: number): string {
    return `Captured revenue across ${count} periods`;
  }

  private loadCategories(): void {
    this.productService.listCategories().subscribe({
      next: (cats) => this.categories.set(cats),
      error: () => undefined,
    });
  }

  protected loadProducts(): void {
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

  protected changeProductPage(page: number): void {
    if (page < 0 || page >= this.productTotalPages()) return;
    this.productPage.set(page);
    this.loadProducts();
  }

  protected updateProductFilter(filter: 'all' | 'active' | 'archived'): void {
    this.productActiveFilter = filter;
    this.productPage.set(0);
    this.loadProducts();
  }

  protected updateOrderFilter(status: OrderStatus | ''): void {
    this.orderStatusFilter = status;
    this.orderPage.set(0);
    this.loadOrders();
  }

  protected openOrderDrawer(orderId: number): void {
    this.selectedOrderId.set(orderId);
  }

  protected closeOrderDrawer(): void {
    this.selectedOrderId.set(null);
  }

  protected selectedOrder(): OrderSummaryDto | null {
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
