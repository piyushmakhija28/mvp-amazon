package com.amazon.mvp.controller;

import com.amazon.mvp.service.AdminCatalogCouponService;
import com.amazon.mvp.service.AdminOperationsService;
import com.amazon.mvp.service.AdminServices;
import com.amazon.mvp.service.AdminDashboardAnalyticsService;
import com.amazon.mvp.service.AdminOrderCsvExporter;
import com.amazon.mvp.service.ReturnService;
import com.amazon.mvp.service.SupportTicketService;

import com.amazon.mvp.dto.AdminDashboardDto;
import com.amazon.mvp.dto.AdminReviewDto;
import com.amazon.mvp.dto.CategoryDto;
import com.amazon.mvp.dto.CodCollectionDto;
import com.amazon.mvp.dto.CouponDto;
import com.amazon.mvp.dto.InventoryAdjustmentDto;
import com.amazon.mvp.dto.ProductDto;
import com.amazon.mvp.dto.ReturnRequestDto;
import com.amazon.mvp.dto.SupportTicketDto;
import com.amazon.mvp.enums.ReturnStatus;
import com.amazon.mvp.enums.SupportTicketPriority;
import com.amazon.mvp.enums.SupportTicketStatus;
import com.amazon.mvp.form.CategoryForm;
import com.amazon.mvp.form.CouponForm;
import com.amazon.mvp.form.InventoryAdjustmentForm;
import com.amazon.mvp.form.ProductCreateForm;
import com.amazon.mvp.form.ProductUpdateForm;
import com.amazon.mvp.form.ReturnDecisionForm;
import com.amazon.mvp.form.ReviewModerationForm;
import com.amazon.mvp.form.SupportTicketAdminUpdateForm;
import com.amazon.mvp.form.SupportTicketMessageForm;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.validation.ValidationSequence;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.dto.OrderDto;
import com.amazon.mvp.dto.OrderSummaryDto;
import com.amazon.mvp.dto.UserDto;
import com.amazon.mvp.dto.UserSummaryDto;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import com.amazon.mvp.form.CodCollectionForm;
import com.amazon.mvp.form.UserRoleUpdateForm;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.HttpHeaders;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * REST controller exposing store administrator dashboard metrics, catalog CRUD, and order fulfillment endpoints.
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin", description = "Store administrator dashboard metrics, catalog CRUD, and order fulfillment")
public class AdminController {

    private final AdminOrderCsvExporter orderCsvExporter;

    @GetMapping(value = "/orders/export", produces = "text/csv")
    @Operation(summary = "Export filtered orders as CSV")
    public void exportOrders(@RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) String q, HttpServletResponse response) throws IOException {
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=orders.csv");
        response.setContentType("text/csv;charset=UTF-8");
        orderCsvExporter.write(status, q, response.getOutputStream());
    }

    private final AdminServices AdminServices;
    private final AdminDashboardAnalyticsService dashboardAnalyticsService;
    private final AdminCatalogCouponService adminCatalogCouponService;
    private final ReturnService returnService;
    private final AdminOperationsService adminOperationsService;
    private final SupportTicketService supportTicketService;

    /**
     * Returns aggregate dashboard KPIs for store administrators.
     *
     * @return wrapped AdminDashboardDto
     */
    @GetMapping("/dashboard")
    @Operation(summary = "Get admin dashboard KPIs")
    public ResponseEntity<ApiResponseDto<AdminDashboardDto>> getDashboardStats() {
        ApiResponseDto<AdminDashboardDto> response = AdminServices.getDashboardStats();
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /** Returns bounded, period-based commerce analytics for the admin dashboard. */
    @GetMapping("/dashboard/analytics")
    @Operation(summary = "Get period-based admin dashboard analytics")
    public ResponseEntity<ApiResponseDto<com.amazon.mvp.dto.AdminDashboardAnalyticsDto>> getDashboardAnalytics(
            @RequestParam(defaultValue = "7d") String range) {
        ApiResponseDto<com.amazon.mvp.dto.AdminDashboardAnalyticsDto> response =
                dashboardAnalyticsService.getAnalytics(range);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /** Lists active and archived catalog products for administrative management. */
    @GetMapping("/products")
    @Operation(summary = "List catalog products including archived products")
    public ResponseEntity<ApiResponseDto<PageResponseDto<ProductDto>>> listProducts(
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        ApiResponseDto<PageResponseDto<ProductDto>> response = AdminServices.listProducts(active, page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Creates a new catalog product.
     *
     * @param form validated product creation form
     * @return wrapped ProductDto with HTTP 201
     */
    @PostMapping("/products")
    @Operation(summary = "Create a new product")
    public ResponseEntity<ApiResponseDto<ProductDto>> createProduct(
            @RequestBody @Validated(ValidationSequence.class) ProductCreateForm form) {
        ApiResponseDto<ProductDto> response = AdminServices.createProduct(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Updates an existing catalog product.
     *
     * @param productId product identifier
     * @param form      validated product update form
     * @return wrapped ProductDto
     */
    @PutMapping("/products/{productId}")
    @Operation(summary = "Update an existing product")
    public ResponseEntity<ApiResponseDto<ProductDto>> updateProduct(
            @PathVariable Long productId,
            @RequestBody @Validated(ValidationSequence.class) ProductUpdateForm form) {
        ApiResponseDto<ProductDto> response = AdminServices.updateProduct(productId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Soft-deletes a catalog product.
     *
     * @param productId product identifier
     * @return wrapped empty response
     */
    @DeleteMapping("/products/{productId}")
    @Operation(summary = "Archive/delete a product")
    public ResponseEntity<ApiResponseDto<Void>> deleteProduct(@PathVariable Long productId) {
        ApiResponseDto<Void> response = AdminServices.deleteProduct(productId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Lists paginated platform orders with optional status filter.
     *
     * @param status optional order status filter
     * @param page   zero-based page index
     * @param size   page size
     * @return wrapped PageResponseDto of OrderSummaryDto
     */
    @GetMapping("/orders")
    @Operation(summary = "List all customer orders")
    public ResponseEntity<ApiResponseDto<PageResponseDto<OrderSummaryDto>>> listOrders(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        ApiResponseDto<PageResponseDto<OrderSummaryDto>> response = AdminServices.listOrders(status, page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Updates an order's fulfillment status.
     *
     * @param orderId order identifier
     * @param form    validated status update form
     * @return wrapped OrderDto
     */
    @PatchMapping("/orders/{orderId}/status")
    @Operation(summary = "Update order fulfillment status")
    public ResponseEntity<ApiResponseDto<OrderDto>> updateOrderStatus(
            @PathVariable Long orderId,
            @RequestBody @Validated(ValidationSequence.class) OrderStatusUpdateForm form) {
        ApiResponseDto<OrderDto> response = AdminServices.updateOrderStatus(orderId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /** Records that cash for a delivered COD order was collected and audits the administrator and receipt reference. */
    @PostMapping("/orders/{orderId}/cod-collection")
    @Operation(summary = "Record cash collection for a delivered COD order")
    public ResponseEntity<ApiResponseDto<CodCollectionDto>> recordCodCollection(
            @PathVariable Long orderId,
            @RequestBody @Validated(ValidationSequence.class) CodCollectionForm form) {
        ApiResponseDto<CodCollectionDto> response = AdminServices.recordCodCollection(orderId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Lists paginated platform users.
     *
     * @param page zero-based page index
     * @param size page size
     * @return wrapped PageResponseDto of UserSummaryDto
     */
    @GetMapping("/users")
    @Operation(summary = "List all platform users")
    public ResponseEntity<ApiResponseDto<PageResponseDto<UserSummaryDto>>> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        ApiResponseDto<PageResponseDto<UserSummaryDto>> response = AdminServices.listUsers(page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Updates a user's role or enabled status.
     *
     * @param userId target user identifier
     * @param form   validated role update form
     * @return wrapped UserDto
     */
    @PatchMapping("/users/{userId}/role")
    @Operation(summary = "Update a user's role or active status")
    public ResponseEntity<ApiResponseDto<UserDto>> updateUserRole(
            @PathVariable Long userId,
            @RequestBody @Validated(ValidationSequence.class) UserRoleUpdateForm form) {
        ApiResponseDto<UserDto> response = AdminServices.updateUserRole(userId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Lists all catalog categories (active and archived) for administrative management.
     *
     * @return wrapped list of CategoryDto
     */
    @GetMapping("/categories")
    @Operation(summary = "List all catalog categories including archived")
    public ResponseEntity<ApiResponseDto<List<CategoryDto>>> listCategories() {
        ApiResponseDto<List<CategoryDto>> response = adminCatalogCouponService.listAllCategories();
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Creates a new catalog category.
     *
     * @param form validated category creation payload
     * @return wrapped CategoryDto with HTTP 201
     */
    @PostMapping("/categories")
    @Operation(summary = "Create a catalog category")
    public ResponseEntity<ApiResponseDto<CategoryDto>> createCategory(
            @RequestBody @Validated(ValidationSequence.class) CategoryForm form) {
        ApiResponseDto<CategoryDto> response = adminCatalogCouponService.createCategory(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Updates an existing catalog category.
     *
     * @param categoryId category identifier
     * @param form       validated category update payload
     * @return wrapped updated CategoryDto
     */
    @PutMapping("/categories/{categoryId}")
    @Operation(summary = "Update a catalog category")
    public ResponseEntity<ApiResponseDto<CategoryDto>> updateCategory(
            @PathVariable Long categoryId,
            @RequestBody @Validated(ValidationSequence.class) CategoryForm form) {
        ApiResponseDto<CategoryDto> response = adminCatalogCouponService.updateCategory(categoryId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Archives a category with linked products or deletes an unused category.
     *
     * @param categoryId category identifier
     * @return wrapped empty confirmation
     */
    @DeleteMapping("/categories/{categoryId}")
    @Operation(summary = "Archive or delete a catalog category")
    public ResponseEntity<ApiResponseDto<Void>> deleteCategory(@PathVariable Long categoryId) {
        ApiResponseDto<Void> response = adminCatalogCouponService.deleteOrArchiveCategory(categoryId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Lists paginated promotional coupons for administrative management.
     *
     * @param page zero-based page index
     * @param size page size
     * @return wrapped PageResponseDto of CouponDto
     */
    @GetMapping("/coupons")
    @Operation(summary = "List promotional coupons")
    public ResponseEntity<ApiResponseDto<PageResponseDto<CouponDto>>> listCoupons(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        ApiResponseDto<PageResponseDto<CouponDto>> response = adminCatalogCouponService.listCoupons(page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Creates a new promotional coupon.
     *
     * @param form validated coupon creation payload
     * @return wrapped CouponDto with HTTP 201
     */
    @PostMapping("/coupons")
    @Operation(summary = "Create a promotional coupon")
    public ResponseEntity<ApiResponseDto<CouponDto>> createCoupon(
            @RequestBody @Validated(ValidationSequence.class) CouponForm form) {
        ApiResponseDto<CouponDto> response = adminCatalogCouponService.createCoupon(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Updates an existing promotional coupon.
     *
     * @param couponId coupon identifier
     * @param form     validated coupon update payload
     * @return wrapped updated CouponDto
     */
    @PutMapping("/coupons/{couponId}")
    @Operation(summary = "Update a promotional coupon")
    public ResponseEntity<ApiResponseDto<CouponDto>> updateCoupon(
            @PathVariable Long couponId,
            @RequestBody @Validated(ValidationSequence.class) CouponForm form) {
        ApiResponseDto<CouponDto> response = adminCatalogCouponService.updateCoupon(couponId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Deactivates an existing promotional coupon.
     *
     * @param couponId coupon identifier
     * @return wrapped empty confirmation
     */
    @DeleteMapping("/coupons/{couponId}")
    @Operation(summary = "Deactivate a promotional coupon")
    public ResponseEntity<ApiResponseDto<Void>> deactivateCoupon(@PathVariable Long couponId) {
        ApiResponseDto<Void> response = adminCatalogCouponService.deactivateCoupon(couponId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Lists paginated customer return and exchange requests with an optional status filter.
     *
     * @param status optional return status filter
     * @param page   zero-based page index
     * @param size   page size
     * @return wrapped PageResponseDto of ReturnRequestDto
     */
    @GetMapping("/returns")
    @Operation(summary = "List customer return requests for administration")
    public ResponseEntity<ApiResponseDto<PageResponseDto<ReturnRequestDto>>> listReturns(
            @RequestParam(required = false) ReturnStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        ApiResponseDto<PageResponseDto<ReturnRequestDto>> response = returnService.listAdminReturns(status, page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Advances a return request through approval, receipt/restock, and refund/exchange completion.
     *
     * @param returnId return request identifier
     * @param form     validated administrative decision payload
     * @return wrapped updated ReturnRequestDto
     */
    @PatchMapping("/returns/{returnId}")
    @Operation(summary = "Process an administrative return decision")
    public ResponseEntity<ApiResponseDto<ReturnRequestDto>> processReturnDecision(
            @PathVariable Long returnId,
            @RequestBody @Validated(ValidationSequence.class) ReturnDecisionForm form) {
        ApiResponseDto<ReturnRequestDto> response = returnService.processReturnDecision(returnId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Records a reason-coded inventory stock adjustment for a product.
     *
     * @param productId target product identifier
     * @param form      validated inventory adjustment payload
     * @return wrapped InventoryAdjustmentDto with HTTP 201
     */
    @PostMapping("/products/{productId}/inventory-adjustments")
    @Operation(summary = "Record a reason-coded inventory stock adjustment")
    public ResponseEntity<ApiResponseDto<InventoryAdjustmentDto>> adjustInventory(
            @PathVariable Long productId,
            @RequestBody @Validated(ValidationSequence.class) InventoryAdjustmentForm form) {
        ApiResponseDto<InventoryAdjustmentDto> response = adminOperationsService.adjustInventory(productId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Lists paginated inventory adjustment audit entries, optionally filtered by product.
     *
     * @param productId optional product identifier filter
     * @param page      zero-based page index
     * @param size      page size
     * @return wrapped PageResponseDto of InventoryAdjustmentDto
     */
    @GetMapping("/inventory-adjustments")
    @Operation(summary = "List inventory adjustment audit entries")
    public ResponseEntity<ApiResponseDto<PageResponseDto<InventoryAdjustmentDto>>> listInventoryAdjustments(
            @RequestParam(required = false) Long productId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        ApiResponseDto<PageResponseDto<InventoryAdjustmentDto>> response =
                adminOperationsService.listInventoryAdjustments(productId, page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Lists paginated customer reviews for administrative moderation.
     *
     * @param hidden optional visibility filter
     * @param page   zero-based page index
     * @param size   page size
     * @return wrapped PageResponseDto of AdminReviewDto
     */
    @GetMapping("/reviews")
    @Operation(summary = "List customer reviews for moderation")
    public ResponseEntity<ApiResponseDto<PageResponseDto<AdminReviewDto>>> listAdminReviews(
            @RequestParam(required = false) Boolean hidden,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        ApiResponseDto<PageResponseDto<AdminReviewDto>> response =
                adminOperationsService.listAdminReviews(hidden, page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Hides or restores a customer review and recalculates product rating aggregates.
     *
     * @param reviewId review identifier
     * @param form     validated moderation payload
     * @return wrapped updated AdminReviewDto
     */
    @PatchMapping("/reviews/{reviewId}/moderation")
    @Operation(summary = "Hide or restore a customer review")
    public ResponseEntity<ApiResponseDto<AdminReviewDto>> moderateReview(
            @PathVariable Long reviewId,
            @RequestBody @Validated(ValidationSequence.class) ReviewModerationForm form) {
        ApiResponseDto<AdminReviewDto> response = adminOperationsService.moderateReview(reviewId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Lists paginated customer support tickets for administrative triage.
     *
     * @param status   optional status filter
     * @param priority optional priority filter
     * @param page     zero-based page index
     * @param size     page size
     * @return wrapped PageResponseDto of SupportTicketDto
     */
    @GetMapping("/tickets")
    @Operation(summary = "List customer support tickets for administration")
    public ResponseEntity<ApiResponseDto<PageResponseDto<SupportTicketDto>>> listAdminTickets(
            @RequestParam(required = false) SupportTicketStatus status,
            @RequestParam(required = false) SupportTicketPriority priority,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        ApiResponseDto<PageResponseDto<SupportTicketDto>> response =
                supportTicketService.listAdminTickets(status, priority, page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Retrieves a support ticket and its conversation thread for administrative review.
     *
     * @param ticketId support ticket identifier
     * @return wrapped SupportTicketDto
     */
    @GetMapping("/tickets/{ticketId}")
    @Operation(summary = "Get support ticket details for administration")
    public ResponseEntity<ApiResponseDto<SupportTicketDto>> getAdminTicket(@PathVariable Long ticketId) {
        ApiResponseDto<SupportTicketDto> response = supportTicketService.getAdminTicket(ticketId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Posts an administrative reply to a customer support ticket.
     *
     * @param ticketId support ticket identifier
     * @param form     validated reply message payload
     * @return wrapped updated SupportTicketDto
     */
    @PostMapping("/tickets/{ticketId}/messages")
    @Operation(summary = "Reply to a customer support ticket as admin")
    public ResponseEntity<ApiResponseDto<SupportTicketDto>> replyAsAdmin(
            @PathVariable Long ticketId,
            @RequestBody @Validated(ValidationSequence.class) SupportTicketMessageForm form) {
        ApiResponseDto<SupportTicketDto> response = supportTicketService.replyAsAdmin(ticketId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Updates a support ticket's status, priority, or resolution note.
     *
     * @param ticketId support ticket identifier
     * @param form     validated administrative update payload
     * @return wrapped updated SupportTicketDto
     */
    @PatchMapping("/tickets/{ticketId}")
    @Operation(summary = "Update support ticket status or priority")
    public ResponseEntity<ApiResponseDto<SupportTicketDto>> updateTicketAsAdmin(
            @PathVariable Long ticketId,
            @RequestBody @Validated(ValidationSequence.class) SupportTicketAdminUpdateForm form) {
        ApiResponseDto<SupportTicketDto> response = supportTicketService.updateTicketAsAdmin(ticketId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }
}
