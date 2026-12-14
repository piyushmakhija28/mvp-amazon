import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import type { AdminDashboardAnalyticsDto, AdminDashboardDto } from '../../dto/admin/admin-dashboard.dto';
import type { AdminReviewDto, InventoryAdjustmentDto } from '../../dto/admin/admin-operations.dto';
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
  SupportTicketDto,
  SupportTicketPriority,
  SupportTicketStatus,
  UserDto,
  UserSummaryDto
} from '../../dto/shared';
import type {
  SupportTicketAdminUpdateForm,
  SupportTicketMessageForm
} from '../../forms/shared/support-ticket.form';
import type { CategoryForm, CouponForm } from '../../forms/admin/category-coupon.form';
import type { InventoryAdjustmentForm, ReviewModerationForm } from '../../forms/admin/admin-operations.form';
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

  exportOrders(status?: OrderStatus, q?: string): Observable<Blob> {
    return this.api.getBlob('/admin/orders/export', { status, q });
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

  /**
   * Records a reason-coded inventory stock adjustment for a product.
   *
   * @param productId - Target product identifier
   * @param form - Validated inventory adjustment payload
   * @returns Observable emitting the recorded inventory adjustment ledger entry
   */
  adjustInventory(productId: number, form: InventoryAdjustmentForm): Observable<InventoryAdjustmentDto> {
    return this.api.post<InventoryAdjustmentDto, InventoryAdjustmentForm>(
      `/admin/products/${productId}/inventory-adjustments`,
      form
    );
  }

  /**
   * Lists paginated inventory adjustment audit entries, optionally filtered by product.
   *
   * @param productId - Optional product identifier filter
   * @param page - Zero-based page index
   * @param size - Page size
   * @returns Observable emitting paginated inventory adjustment ledger entries
   */
  listInventoryAdjustments(
    productId?: number,
    page = 0,
    size = 20
  ): Observable<PageDto<InventoryAdjustmentDto>> {
    return this.api.get<PageDto<InventoryAdjustmentDto>>('/admin/inventory-adjustments', {
      productId,
      page,
      size
    });
  }

  /**
   * Lists paginated customer reviews for administrative moderation.
   *
   * @param hidden - Optional visibility filter
   * @param page - Zero-based page index
   * @param size - Page size
   * @returns Observable emitting paginated admin review DTOs
   */
  listAdminReviews(hidden?: boolean, page = 0, size = 20): Observable<PageDto<AdminReviewDto>> {
    return this.api.get<PageDto<AdminReviewDto>>('/admin/reviews', { hidden, page, size });
  }

  /**
   * Hides or restores a customer review and recalculates product rating aggregates.
   *
   * @param reviewId - Review identifier
   * @param form - Moderation visibility and reason payload
   * @returns Observable emitting the updated admin review DTO
   */
  moderateReview(reviewId: number, form: ReviewModerationForm): Observable<AdminReviewDto> {
    return this.api.patch<AdminReviewDto, ReviewModerationForm>(
      `/admin/reviews/${reviewId}/moderation`,
      form
    );
  }

  /**
   * Lists paginated customer support tickets for administrative triage.
   *
   * @param status - Optional status filter
   * @param priority - Optional priority filter
   * @param page - Zero-based page index
   * @param size - Page size
   * @returns Observable emitting paginated support ticket DTOs
   */
  listAdminTickets(
    status?: SupportTicketStatus,
    priority?: SupportTicketPriority,
    page = 0,
    size = 20
  ): Observable<PageDto<SupportTicketDto>> {
    return this.api.get<PageDto<SupportTicketDto>>('/admin/tickets', { status, priority, page, size });
  }

  /**
   * Retrieves a support ticket and its conversation thread for administrative review.
   *
   * @param ticketId - Support ticket identifier
   * @returns Observable emitting the support ticket DTO with messages
   */
  getAdminTicket(ticketId: number): Observable<SupportTicketDto> {
    return this.api.get<SupportTicketDto>(`/admin/tickets/${ticketId}`);
  }

  /**
   * Posts an administrative reply to a customer support ticket.
   *
   * @param ticketId - Support ticket identifier
   * @param form - Validated reply message payload
   * @returns Observable emitting the updated support ticket DTO
   */
  replyAsAdmin(ticketId: number, form: SupportTicketMessageForm): Observable<SupportTicketDto> {
    return this.api.post<SupportTicketDto, SupportTicketMessageForm>(
      `/admin/tickets/${ticketId}/messages`,
      form
    );
  }

  /**
   * Updates a support ticket's status, priority, or resolution note.
   *
   * @param ticketId - Support ticket identifier
   * @param form - Validated administrative update payload
   * @returns Observable emitting the updated support ticket DTO
   */
  updateTicketAsAdmin(
    ticketId: number,
    form: SupportTicketAdminUpdateForm
  ): Observable<SupportTicketDto> {
    return this.api.patch<SupportTicketDto, SupportTicketAdminUpdateForm>(
      `/admin/tickets/${ticketId}`,
      form
    );
  }
}
