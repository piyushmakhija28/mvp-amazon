package com.amazon.mvp.service;

import com.amazon.mvp.dto.AdminDashboardDto;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CodCollectionDto;
import com.amazon.mvp.dto.OrderDto;
import com.amazon.mvp.dto.OrderSummaryDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.ProductDto;
import com.amazon.mvp.dto.UserDto;
import com.amazon.mvp.dto.UserSummaryDto;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import com.amazon.mvp.form.CodCollectionForm;
import com.amazon.mvp.form.ProductCreateForm;
import com.amazon.mvp.form.ProductUpdateForm;
import com.amazon.mvp.form.UserRoleUpdateForm;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service contract providing store administrator dashboard KPIs, catalog management, and order fulfillment operations.
 */
public interface AdminServices {

    /**
     * Computes aggregate store metrics including revenue, order counts, inventory alerts, and user count.
     *
     * @return API response containing AdminDashboardDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<AdminDashboardDto> getDashboardStats();

    /**
     * Creates a new catalog product on behalf of an administrator.
     *
     * @param form validated product creation payload
     * @return API response containing the created ProductDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<ProductDto> createProduct(ProductCreateForm form);

    /** Lists all catalog products, including archived rows so administrators can find and reactivate them. */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<PageResponseDto<ProductDto>> listProducts(Boolean active, int page, int size);

    /**
     * Updates an existing catalog product's details, pricing, stock, or active status.
     *
     * @param productId product identifier
     * @param form      validated product update payload
     * @return API response containing the updated ProductDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<ProductDto> updateProduct(Long productId, ProductUpdateForm form);

    /**
     * Soft-deletes a catalog product by marking it inactive.
     *
     * @param productId product identifier
     * @return API response confirming deletion
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<Void> deleteProduct(Long productId);

    /**
     * Lists paginated platform orders with an optional status filter.
     *
     * @param status optional order status filter
     * @param page   zero-based page index
     * @param size   requested page size
     * @return API response containing paginated OrderSummaryDto items
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<PageResponseDto<OrderSummaryDto>> listOrders(OrderStatus status, int page, int size);

    /**
     * Updates order fulfillment status on behalf of an administrator.
     *
     * @param orderId order identifier
     * @param form    status update payload
     * @return API response containing the updated OrderDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<OrderDto> updateOrderStatus(Long orderId, OrderStatusUpdateForm form);

    /** Records COD cash collection after delivery, preserving the collecting admin and receipt reference. */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<CodCollectionDto> recordCodCollection(Long orderId, CodCollectionForm form);

    /**
     * Lists paginated platform users for administrative management.
     *
     * @param page zero-based page index
     * @param size requested page size
     * @return API response containing paginated UserSummaryDto items
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<PageResponseDto<UserSummaryDto>> listUsers(int page, int size);

    /**
     * Updates a user's role and optional enabled status on behalf of an administrator.
     *
     * @param userId target user identifier
     * @param form   validated role update payload
     * @return API response containing the updated UserDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<UserDto> updateUserRole(Long userId, UserRoleUpdateForm form);
}
