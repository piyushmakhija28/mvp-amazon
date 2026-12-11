package com.amazon.mvp.service;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.OrderNotificationDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.entity.Order;

/**
 * Records and dispatches transactional customer notifications for order and shipment lifecycle events.
 */
public interface OrderNotificationService {

    /**
     * Records and dispatches a notification for an order lifecycle transition.
     *
     * @param order     target order
     * @param eventType semantic event key (e.g. ORDER_PLACED, ORDER_SHIPPED, ORDER_DELIVERED, ORDER_CANCELLED)
     * @param subject   notification subject line
     * @param message   notification body text
     */
    void notifyOrderEvent(Order order, String eventType, String subject, String message);

    /**
     * Lists paginated notifications belonging to the currently authenticated customer.
     *
     * @param page zero-based page index
     * @param size page size
     * @return wrapped PageResponseDto of OrderNotificationDto
     */
    ApiResponseDto<PageResponseDto<OrderNotificationDto>> listMyNotifications(int page, int size);
}
