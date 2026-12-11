package com.amazon.mvp.controller;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.SupportTicketDto;
import com.amazon.mvp.form.SupportTicketCreateForm;
import com.amazon.mvp.form.SupportTicketMessageForm;
import com.amazon.mvp.service.SupportTicketService;
import com.amazon.mvp.validation.ValidationSequence;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing customer support and order issue ticket endpoints.
 */
@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
@Tag(name = "Support Tickets", description = "Customer support and order issue ticket workflows")
public class SupportTicketController {

    private final SupportTicketService supportTicketService;

    /**
     * Opens a new support ticket for the authenticated customer.
     *
     * @param form validated ticket creation payload
     * @return wrapped SupportTicketDto with HTTP 201
     */
    @PostMapping
    @Operation(summary = "Open a new customer support ticket")
    public ResponseEntity<ApiResponseDto<SupportTicketDto>> createTicket(
            @RequestBody @Validated(ValidationSequence.class) SupportTicketCreateForm form) {
        ApiResponseDto<SupportTicketDto> response = supportTicketService.createTicket(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Lists paginated support tickets created by the authenticated customer.
     *
     * @param page zero-based page index
     * @param size page size
     * @return wrapped PageResponseDto of SupportTicketDto
     */
    @GetMapping
    @Operation(summary = "List authenticated customer's support tickets")
    public ResponseEntity<ApiResponseDto<PageResponseDto<SupportTicketDto>>> listMyTickets(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        ApiResponseDto<PageResponseDto<SupportTicketDto>> response =
                supportTicketService.listMyTickets(page, size);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Retrieves a single support ticket and its conversation thread for the owning customer.
     *
     * @param ticketId support ticket identifier
     * @return wrapped SupportTicketDto
     */
    @GetMapping("/{ticketId}")
    @Operation(summary = "Get support ticket details and messages")
    public ResponseEntity<ApiResponseDto<SupportTicketDto>> getMyTicket(@PathVariable Long ticketId) {
        ApiResponseDto<SupportTicketDto> response = supportTicketService.getMyTicket(ticketId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Posts a customer reply to an open support ticket.
     *
     * @param ticketId support ticket identifier
     * @param form     validated reply message payload
     * @return wrapped updated SupportTicketDto
     */
    @PostMapping("/{ticketId}/messages")
    @Operation(summary = "Reply to a customer support ticket")
    public ResponseEntity<ApiResponseDto<SupportTicketDto>> replyToMyTicket(
            @PathVariable Long ticketId,
            @RequestBody @Validated(ValidationSequence.class) SupportTicketMessageForm form) {
        ApiResponseDto<SupportTicketDto> response = supportTicketService.replyToMyTicket(ticketId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Closes a customer's support ticket.
     *
     * @param ticketId support ticket identifier
     * @return wrapped closed SupportTicketDto
     */
    @PatchMapping("/{ticketId}/close")
    @Operation(summary = "Close a customer support ticket")
    public ResponseEntity<ApiResponseDto<SupportTicketDto>> closeMyTicket(@PathVariable Long ticketId) {
        ApiResponseDto<SupportTicketDto> response = supportTicketService.closeMyTicket(ticketId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }
}
