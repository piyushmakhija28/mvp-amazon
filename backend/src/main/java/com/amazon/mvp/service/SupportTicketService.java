package com.amazon.mvp.service;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.dto.SupportTicketDto;
import com.amazon.mvp.enums.SupportTicketPriority;
import com.amazon.mvp.enums.SupportTicketStatus;
import com.amazon.mvp.form.SupportTicketAdminUpdateForm;
import com.amazon.mvp.form.SupportTicketCreateForm;
import com.amazon.mvp.form.SupportTicketMessageForm;

/**
 * Service contract for customer support and order issue ticket workflows.
 */
public interface SupportTicketService {

    /**
     * Opens a new support ticket for the authenticated customer with an initial message.
     *
     * @param form validated ticket creation payload
     * @return wrapped SupportTicketDto
     */
    ApiResponseDto<SupportTicketDto> createTicket(SupportTicketCreateForm form);

    /**
     * Lists paginated support tickets belonging to the authenticated customer.
     *
     * @param page zero-based page index
     * @param size page size
     * @return wrapped PageResponseDto of SupportTicketDto
     */
    ApiResponseDto<PageResponseDto<SupportTicketDto>> listMyTickets(int page, int size);

    /**
     * Retrieves a customer's support ticket and its conversation thread.
     *
     * @param ticketId support ticket identifier
     * @return wrapped SupportTicketDto
     */
    ApiResponseDto<SupportTicketDto> getMyTicket(Long ticketId);

    /**
     * Appends a customer reply to an open support ticket.
     *
     * @param ticketId support ticket identifier
     * @param form     validated reply message payload
     * @return wrapped updated SupportTicketDto
     */
    ApiResponseDto<SupportTicketDto> replyToMyTicket(Long ticketId, SupportTicketMessageForm form);

    /**
     * Closes a customer's support ticket.
     *
     * @param ticketId support ticket identifier
     * @return wrapped closed SupportTicketDto
     */
    ApiResponseDto<SupportTicketDto> closeMyTicket(Long ticketId);

    /**
     * Lists paginated support tickets for store administrators with optional status and priority filters.
     *
     * @param status   optional status filter
     * @param priority optional priority filter
     * @param page     zero-based page index
     * @param size     page size
     * @return wrapped PageResponseDto of SupportTicketDto
     */
    ApiResponseDto<PageResponseDto<SupportTicketDto>> listAdminTickets(
            SupportTicketStatus status, SupportTicketPriority priority, int page, int size);

    /**
     * Retrieves any support ticket and its conversation thread for administrative review.
     *
     * @param ticketId support ticket identifier
     * @return wrapped SupportTicketDto
     */
    ApiResponseDto<SupportTicketDto> getAdminTicket(Long ticketId);

    /**
     * Appends an administrator reply to a support ticket.
     *
     * @param ticketId support ticket identifier
     * @param form     validated reply message payload
     * @return wrapped updated SupportTicketDto
     */
    ApiResponseDto<SupportTicketDto> replyAsAdmin(Long ticketId, SupportTicketMessageForm form);

    /**
     * Updates a support ticket's status, priority, or resolution note as an administrator.
     *
     * @param ticketId support ticket identifier
     * @param form     validated administrative update payload
     * @return wrapped updated SupportTicketDto
     */
    ApiResponseDto<SupportTicketDto> updateTicketAsAdmin(Long ticketId, SupportTicketAdminUpdateForm form);
}
