package com.amazon.mvp.controller;

import com.amazon.mvp.service.OrderServices;
import com.amazon.mvp.service.ReturnService;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.ReturnRequestDto;
import com.amazon.mvp.validation.ValidationSequence;
import com.amazon.mvp.dto.OrderDto;
import com.amazon.mvp.dto.OrderQuoteDto;
import com.amazon.mvp.dto.OrderSummaryDto;
import com.amazon.mvp.form.OrderCreateForm;
import com.amazon.mvp.form.OrderQuoteForm;
import com.amazon.mvp.form.ReturnRequestCreateForm;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing customer order creation, history listing, detail lookup, and cancellation endpoints.
 */
@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Checkout, order history, details, and cancellation")
public class OrderController {

    private final OrderServices OrderServices;
    private final ReturnService returnService;

    /**
     * Lists paginated order summaries for the authenticated customer.
     *
     * @param page zero-based page index
     * @param size page size
     * @return wrapped PageResponseDto of OrderSummaryDto
     */
    @GetMapping
    @Operation(summary = "List customer orders")
    public ResponseEntity<ApiResponseDto<PageResponseDto<OrderSummaryDto>>> listMyOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        ApiResponseDto<PageResponseDto<OrderSummaryDto>> response = OrderServices.listMyOrders(page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Creates a new customer order with GST and shipping calculations.
     *
     * @param form validated order creation form
     * @return wrapped OrderDto with HTTP 201
     */
    @PostMapping
    @Operation(summary = "Create a new order")
    public ResponseEntity<ApiResponseDto<OrderDto>> createOrder(
            @RequestBody @Validated(ValidationSequence.class) OrderCreateForm form) {
        ApiResponseDto<OrderDto> response = OrderServices.createOrder(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Computes a server-authoritative checkout quote with optional promotional coupon discount.
     *
     * @param form validated quote request form
     * @return wrapped OrderQuoteDto
     */
    @PostMapping("/quote")
    @Operation(summary = "Calculate checkout quote with optional coupon")
    public ResponseEntity<ApiResponseDto<OrderQuoteDto>> quoteOrder(
            @RequestBody @Validated(ValidationSequence.class) OrderQuoteForm form) {
        ApiResponseDto<OrderQuoteDto> response = OrderServices.quoteOrder(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Retrieves full order details and line items by order identifier.
     *
     * @param orderId order identifier
     * @return wrapped OrderDto
     */
    @GetMapping("/{orderId}")
    @Operation(summary = "Get order details")
    public ResponseEntity<ApiResponseDto<OrderDto>> getOrderById(@PathVariable Long orderId) {
        ApiResponseDto<OrderDto> response = OrderServices.getOrderById(orderId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Cancels an unshipped order and restores inventory if previously deducted.
     *
     * @param orderId order identifier
     * @return wrapped OrderDto
     */
    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "Cancel an order")
    public ResponseEntity<ApiResponseDto<OrderDto>> cancelOrder(@PathVariable Long orderId) {
        ApiResponseDto<OrderDto> response = OrderServices.cancelOrder(orderId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Submits a return or exchange request for eligible items in a delivered order.
     *
     * @param orderId target order identifier
     * @param form    validated return request payload
     * @return wrapped ReturnRequestDto with HTTP 201
     */
    @PostMapping("/{orderId}/returns")
    @Operation(summary = "Submit a return or exchange request for a delivered order")
    public ResponseEntity<ApiResponseDto<ReturnRequestDto>> createReturnRequest(
            @PathVariable Long orderId,
            @RequestBody @Validated(ValidationSequence.class) ReturnRequestCreateForm form) {
        ApiResponseDto<ReturnRequestDto> response = returnService.createReturnRequest(orderId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }
}
