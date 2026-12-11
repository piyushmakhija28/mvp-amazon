package com.amazon.mvp.service;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.OrderDto;
import com.amazon.mvp.dto.OrderItemDto;
import com.amazon.mvp.dto.OrderQuoteDto;
import com.amazon.mvp.dto.OrderSummaryDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.OrderItem;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.OrderQuoteForm;
import com.amazon.mvp.form.OrderStatusUpdateForm;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;

/**
 * Service contract handling customer order creation, retrieval, cancellation, and administrative status transitions.
 */
public interface OrderServices {

    /**
     * Validates product availability, computes 18% GST and shipping totals, and creates a new order.
     *
     * @param form order creation payload
     * @return API response containing the created OrderDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<OrderDto> createOrder(OrderCreateForm form);

    /**
     * Computes a server-authoritative checkout quote including GST, shipping, and optional coupon discount.
     *
     * @param form quote request containing line items and optional coupon code
     * @return API response containing OrderQuoteDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<OrderQuoteDto> quoteOrder(OrderQuoteForm form);

    /**
     * Retrieves paginated order summaries for the currently authenticated customer.
     *
     * @param page zero-based page index
     * @param size requested page size
     * @return API response containing paginated OrderSummaryDto items
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<PageResponseDto<OrderSummaryDto>> listMyOrders(int page, int size);

    /**
     * Retrieves full details for a specific order owned by the current user or any order for an administrator.
     *
     * @param orderId order identifier
     * @return API response containing OrderDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<OrderDto> getOrderById(Long orderId);

    /**
     * Cancels an order if it has not yet shipped and restores inventory when stock was already deducted.
     *
     * @param orderId order identifier
     * @return API response containing the updated OrderDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<OrderDto> cancelOrder(Long orderId);

    /**
     * Updates the fulfillment status of an order on behalf of an administrator.
     *
     * @param orderId order identifier
     * @param form    status update payload
     * @return API response containing the updated OrderDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRED)
    ApiResponseDto<OrderDto> updateOrderStatus(Long orderId, OrderStatusUpdateForm form);

    /**
     * Loads an order entity ensuring ownership or ADMIN role privileges.
     *
     * @param orderId order identifier
     * @param user    authenticated user
     * @return resolved Order entity
     */
    @Transactional(propagation = Propagation.SUPPORTS, readOnly = true)
    Order getOrderEntityForUser(Long orderId, User user);

    /**
     * Maps an Order entity into a lightweight OrderSummaryDto.
     *
     * @param order persistent Order entity
     * @return mapped OrderSummaryDto
     */
    OrderSummaryDto toOrderSummaryDto(Order order);

    /**
     * Maps an order page to lightweight summaries using a single grouped item-quantity query.
     *
     * @param orders persistent order page
     * @return mapped summary page
     */
    Page<OrderSummaryDto> toOrderSummaryDtos(Page<Order> orders);

    /**
     * Maps an OrderItem entity into an OrderItemDto.
     *
     * @param item persistent OrderItem entity
     * @return mapped OrderItemDto
     */
    OrderItemDto toOrderItemDto(OrderItem item);
}
