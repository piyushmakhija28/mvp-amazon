package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.ReturnRequestDto;
import com.amazon.mvp.dto.ReturnRequestItemDto;
import com.amazon.mvp.entity.Order;
import com.amazon.mvp.entity.OrderItem;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.ReturnRequest;
import com.amazon.mvp.entity.ReturnRequestItem;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.OrderStatus;
import com.amazon.mvp.enums.ReturnStatus;
import com.amazon.mvp.enums.ReturnType;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ForbiddenException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.ReturnDecisionForm;
import com.amazon.mvp.form.ReturnRequestCreateForm;
import com.amazon.mvp.repository.OrderRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.ReturnRequestRepository;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.OrderNotificationService;
import com.amazon.mvp.service.ReturnService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service implementation enforcing return eligibility, anti-over-return guards, atomic restocking, and refund states.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReturnServiceImpl implements ReturnService {

    private static final int RETURN_WINDOW_DAYS = 14;
    private static final int MAX_PAGE_SIZE = 100;

    private final ReturnRequestRepository returnRequestRepository;
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final OrderNotificationService orderNotificationService;

    @Override
    @Transactional
    public ApiResponseDto<ReturnRequestDto> createReturnRequest(Long orderId, ReturnRequestCreateForm form) {
        User currentUser = SecurityUtils.getCurrentUser();
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        if (!order.getUser().getId().equals(currentUser.getId())) {
            throw new ForbiddenException("You do not have access to this order");
        }
        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new BusinessConflictException("Only delivered orders are eligible for return or exchange");
        }
        LocalDateTime deliveredAt = order.getDeliveredAt() != null ? order.getDeliveredAt() : order.getUpdatedAt();
        if (deliveredAt != null && deliveredAt.plusDays(RETURN_WINDOW_DAYS).isBefore(LocalDateTime.now())) {
            throw new BusinessConflictException("Return window of " + RETURN_WINDOW_DAYS + " days has expired");
        }

        Map<Long, OrderItem> itemsById = order.getItems().stream()
                .collect(Collectors.toMap(OrderItem::getId, item -> item));
        Set<Long> seenItemIds = new HashSet<>();
        BigDecimal totalRequestedRefund = BigDecimal.ZERO;

        ReturnRequest returnRequest = ReturnRequest.builder()
                .returnNumber("RET-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                        + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase())
                .order(order)
                .user(currentUser)
                .returnType(form.getReturnType())
                .status(ReturnStatus.REQUESTED)
                .reason(form.getReason().trim())
                .build();

        for (ReturnRequestCreateForm.ReturnLineItemForm lineForm : form.getItems()) {
            if (!seenItemIds.add(lineForm.getOrderItemId())) {
                throw new BadRequestException("Duplicate orderItemId in return request: " + lineForm.getOrderItemId());
            }
            OrderItem orderItem = itemsById.get(lineForm.getOrderItemId());
            if (orderItem == null) {
                throw new BadRequestException("Order item does not belong to order: " + lineForm.getOrderItemId());
            }
            int alreadyReturned = returnRequestRepository.sumActiveReturnedQuantityByOrderItemId(orderItem.getId());
            if (alreadyReturned + lineForm.getQuantity() > orderItem.getQuantity()) {
                throw new BusinessConflictException("Return quantity exceeds remaining eligible quantity for item "
                        + orderItem.getProductTitle());
            }

            BigDecimal lineRefund = form.getReturnType() == ReturnType.REFUND
                    ? orderItem.getLineTotal()
                            .multiply(BigDecimal.valueOf(lineForm.getQuantity()))
                            .divide(BigDecimal.valueOf(orderItem.getQuantity()), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            totalRequestedRefund = totalRequestedRefund.add(lineRefund);

            returnRequest.addItem(ReturnRequestItem.builder()
                    .orderItem(orderItem)
                    .quantity(lineForm.getQuantity())
                    .refundAmount(lineRefund)
                    .build());
        }

        if (form.getReturnType() == ReturnType.REFUND) {
            BigDecimal committedRefund = returnRequestRepository.sumCommittedRefundAmountByOrderId(order.getId());
            BigDecimal remainingRefundable = order.getGrandTotal().subtract(committedRefund).max(BigDecimal.ZERO);
            totalRequestedRefund = totalRequestedRefund.min(remainingRefundable).setScale(2, RoundingMode.HALF_UP);
        }
        returnRequest.setRefundAmount(totalRequestedRefund);

        ReturnRequest saved = returnRequestRepository.save(returnRequest);
        orderNotificationService.notifyOrderEvent(
                order,
                "RETURN_REQUESTED",
                "Return " + saved.getReturnNumber() + " submitted",
                "Your " + saved.getReturnType().name().toLowerCase() + " request for order "
                        + order.getOrderNumber() + " has been received.");
        log.info("Created returnId={} returnNumber={} orderId={} userId={}",
                saved.getId(), saved.getReturnNumber(), order.getId(), currentUser.getId());
        return ApiResponseDto.ok(toDto(saved), ServiceMessageConstants.RETURN_CREATED, 201);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<PageResponseDto<ReturnRequestDto>> listMyReturns(int page, int size) {
        User currentUser = SecurityUtils.getCurrentUser();
        Page<ReturnRequestDto> mapped = returnRequestRepository
                .findByUserIdOrderByCreatedAtDescIdDesc(
                        currentUser.getId(), PageRequest.of(Math.max(0, page), clampSize(size)))
                .map(this::toDto);
        return ApiResponseDto.ok(PageResponseDto.from(mapped), ServiceMessageConstants.RETURNS_FETCHED, 200);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<ReturnRequestDto> getReturnById(Long returnId) {
        User currentUser = SecurityUtils.getCurrentUser();
        ReturnRequest request = returnRequestRepository.findById(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Return request not found: " + returnId));
        boolean isAdmin = currentUser.getRole() == Role.ADMIN;
        if (!isAdmin && !request.getUser().getId().equals(currentUser.getId())) {
            throw new ForbiddenException("You do not have access to this return request");
        }
        return ApiResponseDto.ok(toDto(request), ServiceMessageConstants.RETURN_FETCHED, 200);
    }

    @Override
    @Transactional
    public ApiResponseDto<ReturnRequestDto> cancelReturn(Long returnId) {
        User currentUser = SecurityUtils.getCurrentUser();
        ReturnRequest request = returnRequestRepository.findByIdForUpdate(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Return request not found: " + returnId));
        if (!request.getUser().getId().equals(currentUser.getId())) {
            throw new ForbiddenException("You do not have access to this return request");
        }
        if (request.getStatus() != ReturnStatus.REQUESTED) {
            throw new BusinessConflictException("Only pending return requests can be cancelled by the customer");
        }
        request.setStatus(ReturnStatus.CANCELLED);
        request.setCompletedAt(LocalDateTime.now());
        ReturnRequest saved = returnRequestRepository.save(request);
        log.info("Cancelled returnId={} by userId={}", saved.getId(), currentUser.getId());
        return ApiResponseDto.ok(toDto(saved), ServiceMessageConstants.RETURN_CANCELLED, 200);
    }

    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<PageResponseDto<ReturnRequestDto>> listAdminReturns(ReturnStatus status, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), clampSize(size));
        Page<ReturnRequest> raw = status != null
                ? returnRequestRepository.findByStatusOrderByCreatedAtDescIdDesc(status, pageable)
                : returnRequestRepository.findAllByOrderByCreatedAtDescIdDesc(pageable);
        return ApiResponseDto.ok(PageResponseDto.from(raw.map(this::toDto)), ServiceMessageConstants.RETURNS_FETCHED, 200);
    }

    @Override
    @Transactional
    public ApiResponseDto<ReturnRequestDto> processReturnDecision(Long returnId, ReturnDecisionForm form) {
        User adminUser = SecurityUtils.getCurrentUser();
        ReturnRequest request = returnRequestRepository.findByIdForUpdate(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Return request not found: " + returnId));

        if (!request.getStatus().canTransitionTo(form.getStatus())) {
            throw new BusinessConflictException("Invalid return status transition: "
                    + request.getStatus() + " -> " + form.getStatus());
        }
        if (form.getStatus() == ReturnStatus.REFUNDED && request.getReturnType() != ReturnType.REFUND) {
            throw new BusinessConflictException("Cannot mark an exchange request as REFUNDED");
        }
        if (form.getStatus() == ReturnStatus.EXCHANGED && request.getReturnType() != ReturnType.EXCHANGE) {
            throw new BusinessConflictException("Cannot mark a refund request as EXCHANGED");
        }

        LocalDateTime now = LocalDateTime.now();
        if (form.getAdminNote() != null && !form.getAdminNote().isBlank()) {
            request.setAdminNote(form.getAdminNote().trim());
        }
        if (form.getStatus() == ReturnStatus.APPROVED || form.getStatus() == ReturnStatus.DECLINED) {
            request.setReviewedBy(adminUser);
            request.setReviewedAt(now);
            if (form.getStatus() == ReturnStatus.DECLINED) {
                request.setCompletedAt(now);
            }
        } else if (form.getStatus() == ReturnStatus.RECEIVED) {
            request.setReceivedAt(now);
            if (Boolean.TRUE.equals(form.getRestock()) && !request.isRestocked()) {
                restockReturnedItems(request);
                request.setRestocked(true);
            }
        } else if (form.getStatus() == ReturnStatus.REFUNDED || form.getStatus() == ReturnStatus.EXCHANGED) {
            request.setCompletedAt(now);
        }

        request.setStatus(form.getStatus());
        ReturnRequest saved = returnRequestRepository.save(request);
        orderNotificationService.notifyOrderEvent(
                saved.getOrder(),
                "RETURN_" + saved.getStatus().name(),
                "Return " + saved.getReturnNumber() + " " + saved.getStatus().name().toLowerCase(),
                "Your return request " + saved.getReturnNumber() + " is now " + saved.getStatus().name() + ".");
        log.info("Updated returnId={} status={} adminId={}", saved.getId(), saved.getStatus(), adminUser.getId());
        return ApiResponseDto.ok(toDto(saved), ServiceMessageConstants.RETURN_UPDATED, 200);
    }

    private void restockReturnedItems(ReturnRequest request) {
        for (ReturnRequestItem item : request.getItems()) {
            Product product = productRepository.findByIdForUpdate(item.getOrderItem().getProduct().getId())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Product not found for restock: " + item.getOrderItem().getProduct().getId()));
            product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
            productRepository.save(product);
        }
    }

    private int clampSize(int size) {
        return Math.min(Math.max(1, size), MAX_PAGE_SIZE);
    }

    private ReturnRequestDto toDto(ReturnRequest request) {
        List<ReturnRequestItemDto> itemDtos = request.getItems().stream()
                .map(item -> ReturnRequestItemDto.builder()
                        .orderItemId(item.getOrderItem().getId())
                        .productId(item.getOrderItem().getProduct().getId())
                        .productTitle(item.getOrderItem().getProductTitle())
                        .sku(item.getOrderItem().getSku())
                        .quantity(item.getQuantity())
                        .refundAmount(item.getRefundAmount())
                        .build())
                .toList();
        return ReturnRequestDto.builder()
                .id(request.getId())
                .returnNumber(request.getReturnNumber())
                .orderId(request.getOrder().getId())
                .orderNumber(request.getOrder().getOrderNumber())
                .customerName(request.getUser().getFullName())
                .returnType(request.getReturnType())
                .status(request.getStatus())
                .reason(request.getReason())
                .adminNote(request.getAdminNote())
                .refundAmount(request.getRefundAmount())
                .restocked(request.isRestocked())
                .items(itemDtos)
                .reviewedAt(request.getReviewedAt())
                .receivedAt(request.getReceivedAt())
                .completedAt(request.getCompletedAt())
                .createdAt(request.getCreatedAt())
                .build();
    }
}
