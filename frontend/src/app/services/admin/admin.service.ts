import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import type { AdminDashboardAnalyticsDto, AdminDashboardDto } from '../../dto/admin/admin-dashboard.dto';
import type {
  CategoryDto,
  CouponDto,
  OrderDto,
  CodCollectionDto,
  OrderStatus,
  OrderSummaryDto,
  PageDto,
  ProductDto,
  ReturnRequestDto,
  ReturnStatus,
  UserDto,
  UserSummaryDto
} from '../../dto/shared';
import type { CategoryForm, CouponForm } from '../../forms/admin/category-coupon.form';
import type { ReturnDecisionForm } from '../../forms/user/return.form';
import type { OrderStatusUpdateForm } from '../../forms/admin/order-status.form';
import type { CodCollectionForm } from '../../forms/admin/cod-collection.form';
import type { ProductCreateForm, ProductUpdateForm } from '../../forms/admin/product.form';
import type { UserRoleUpdateForm } from '../../forms/shared/auth.form';
import { ApiClientService } from '../shared/api-client.service';

/**
 * Provides administrator dashboard metrics, product CRUD, order fulfillment, and user management.
 */
@Injectable({ providedIn: 'root' })
export class AdminService {
  private readonly api = inject(ApiClientService);

  /**
   * Retrieves aggregate revenue, order, product, and user KPI metrics.
   *
   * @returns Observable emitting the admin dashboard DTO
   */
  getDashboard(): Observable<AdminDashboardDto> {
    return this.api.get<AdminDashboardDto>('/admin/dashboard');
  }

  /** Retrieves real period-based sales and order analytics for the selected dashboard range. */
  getDashboardAnalytics(range: '7d' | '30d' | '12m' = '30d'): Observable<AdminDashboardAnalyticsDto> {
    return this.api.get<AdminDashboardAnalyticsDto>('/admin/dashboard/analytics', { range });
  }

  /** Lists active and archived catalog entries; omit active to include both states. */
  listProducts(active?: boolean, page = 0, size = 50): Observable<PageDto<ProductDto>> {
    return this.api.get<PageDto<ProductDto>>('/admin/products', { active, page, size });
  }

  /**
   * Creates a new product in the catalog.
   *
   * @param form - New product creation payload
   * @returns Observable emitting the created product DTO
   */
  createProduct(form: ProductCreateForm): Observable<ProductDto> {
    return this.api.post<ProductDto, ProductCreateForm>('/admin/products', form);
  }

  /**
   * Updates an existing catalog product.
   *
   * @param productId - Product identifier
   * @param form - Updated product fields
   * @returns Observable emitting the updated product DTO
   */
  updateProduct(productId: number, form: ProductUpdateForm): Observable<ProductDto> {
    return this.api.put<ProductDto, ProductUpdateForm>(`/admin/products/${productId}`, form);
  }

  /**
   * Archives or soft-deletes a product from the catalog.
   *
   * @param productId - Product identifier
   * @returns Observable completing when deleted
   */
  deleteProduct(productId: number): Observable<void> {
    return this.api.delete<void>(`/admin/products/${productId}`);
  }

  /**
   * Lists paginated platform orders with an optional status filter.
   *
   * @param status - Optional order status filter
   * @param page - Zero-based page index
   * @param size - Page size
   * @returns Observable emitting paginated order summaries
   */
  listOrders(status?: OrderStatus, page = 0, size = 20): Observable<PageDto<OrderSummaryDto>> {
    return this.api.get<PageDto<OrderSummaryDto>>('/admin/orders', { status, page, size });
  }

  /**
   * Updates an order's fulfillment status and records a timeline entry.
   *
   * @param orderId - Order identifier
   * @param form - New order status and optional note
   * @returns Observable emitting the updated order DTO
   */
  updateOrderStatus(orderId: number, form: OrderStatusUpdateForm): Observable<OrderDto> {
    return this.api.patch<OrderDto, OrderStatusUpdateForm>(`/admin/orders/${orderId}/status`, form);
  }

  /** Records delivered COD cash collection with a server-authenticated admin audit identity. */
  recordCodCollection(orderId: number, form: CodCollectionForm): Observable<CodCollectionDto> {
    return this.api.post<CodCollectionDto, CodCollectionForm>(`/admin/orders/${orderId}/cod-collection`, form);
  }

  /**
   * Lists paginated registered platform users.
   *
   * @param page - Zero-based page index
   * @param size - Page size
   * @returns Observable emitting paginated user summaries
   */
  listUsers(page = 0, size = 20): Observable<PageDto<UserSummaryDto>> {
    return this.api.get<PageDto<UserSummaryDto>>('/admin/users', { page, size });
  }

  /**
   * Updates a user's authorization role or active enabled state.
   *
   * @param userId - User identifier
   * @param form - Updated role or enabled flag
   * @returns Observable emitting the updated user DTO
   */
  updateUserRole(userId: number, form: UserRoleUpdateForm): Observable<UserDto> {
    return this.api.patch<UserDto, UserRoleUpdateForm>(`/admin/users/${userId}/role`, form);
  }

  /** Lists all catalog categories including archived ones. */
  listCategories(): Observable<readonly CategoryDto[]> {
    return this.api.get<readonly CategoryDto[]>('/admin/categories');
  }

  /** Creates a new catalog category. */
  createCategory(form: CategoryForm): Observable<CategoryDto> {
    return this.api.post<CategoryDto, CategoryForm>('/admin/categories', form);
  }

  /** Updates an existing catalog category. */
  updateCategory(categoryId: number, form: CategoryForm): Observable<CategoryDto> {
    return this.api.put<CategoryDto, CategoryForm>(`/admin/categories/${categoryId}`, form);
  }

  /** Archives or deletes a catalog category. */
  deleteCategory(categoryId: number): Observable<void> {
    return this.api.delete<void>(`/admin/categories/${categoryId}`);
  }

  /** Lists paginated promotional coupons. */
  listCoupons(page = 0, size = 20): Observable<PageDto<CouponDto>> {
    return this.api.get<PageDto<CouponDto>>('/admin/coupons', { page, size });
  }

  /** Creates a new promotional coupon. */
  createCoupon(form: CouponForm): Observable<CouponDto> {
    return this.api.post<CouponDto, CouponForm>('/admin/coupons', form);
  }

  /** Updates an existing promotional coupon. */
  updateCoupon(couponId: number, form: CouponForm): Observable<CouponDto> {
    return this.api.put<CouponDto, CouponForm>(`/admin/coupons/${couponId}`, form);
  }

  /** Deactivates a promotional coupon. */
  deactivateCoupon(couponId: number): Observable<void> {
    return this.api.delete<void>(`/admin/coupons/${couponId}`);
  }

  /** Lists paginated customer return and exchange requests for administration. */
  listReturns(status?: ReturnStatus, page = 0, size = 20): Observable<PageDto<ReturnRequestDto>> {
    return this.api.get<PageDto<ReturnRequestDto>>('/admin/returns', { status, page, size });
  }

  /** Advances a return request through approval, receipt/restock, and refund/exchange completion. */
  processReturnDecision(returnId: number, form: ReturnDecisionForm): Observable<ReturnRequestDto> {
    return this.api.patch<ReturnRequestDto, ReturnDecisionForm>(`/admin/returns/${returnId}`, form);
  }
}
