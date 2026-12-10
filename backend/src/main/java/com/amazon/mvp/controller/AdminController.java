package com.amazon.mvp.controller;

import com.amazon.mvp.service.AdminServices;
import com.amazon.mvp.service.AdminDashboardAnalyticsService;

import com.amazon.mvp.dto.AdminDashboardDto;
import com.amazon.mvp.dto.CodCollectionDto;
import com.amazon.mvp.dto.ProductDto;
import com.amazon.mvp.form.ProductCreateForm;
import com.amazon.mvp.form.ProductUpdateForm;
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

/**
 * REST controller exposing store administrator dashboard metrics, catalog CRUD, and order fulfillment endpoints.
 */
@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin", description = "Store administrator dashboard metrics, catalog CRUD, and order fulfillment")
public class AdminController {

    private final AdminServices AdminServices;
    private final AdminDashboardAnalyticsService dashboardAnalyticsService;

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
}
