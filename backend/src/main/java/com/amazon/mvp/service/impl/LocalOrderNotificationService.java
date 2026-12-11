package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.OrderNotificationDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.OrderNotification;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.repository.OrderNotificationRepository;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.OrderNotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists customer order notifications to the database and emits structured dispatch logs.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LocalOrderNotificationService implements OrderNotificationService {

    private static final int MAX_PAGE_SIZE = 100;

    private final OrderNotificationRepository orderNotificationRepository;

    @Override
    @Transactional
    public void notifyOrderEvent(Order order, String eventType, String subject, String message) {
        if (order == null || order.getUser() == null || order.getUser().getEmail() == null) {
            return;
        }
        OrderNotification notification = OrderNotification.builder()
                .order(order)
                .user(order.getUser())
                .eventType(eventType)
                .recipientEmail(order.getUser().getEmail())
                .subject(subject)
                .message(message)
                .status("SENT")
                .build();
        orderNotificationRepository.save(notification);
        log.info("Dispatched order notification orderId={} orderNumber={} eventType={} recipient={}",
                order.getId(), order.getOrderNumber(), eventType, order.getUser().getEmail());
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<PageResponseDto<OrderNotificationDto>> listMyNotifications(int page, int size) {
        User current = SecurityUtils.getCurrentUser();
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        Page<OrderNotificationDto> mapped = orderNotificationRepository
                .findByUserIdOrderByCreatedAtDesc(current.getId(), PageRequest.of(safePage, safeSize))
                .map(this::toDto);
        return ApiResponseDto.ok(PageResponseDto.from(mapped), ServiceMessageConstants.NOTIFICATIONS_FETCHED, 200);
    }

    private OrderNotificationDto toDto(OrderNotification entity) {
        return OrderNotificationDto.builder()
                .id(entity.getId())
                .orderId(entity.getOrder().getId())
                .orderNumber(entity.getOrder().getOrderNumber())
                .eventType(entity.getEventType())
                .subject(entity.getSubject())
                .message(entity.getMessage())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
