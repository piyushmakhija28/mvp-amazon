import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import type { PageDto, SupportTicketDto } from '../../dto/shared';
import type { SupportTicketCreateForm, SupportTicketMessageForm } from '../../forms/shared/support-ticket.form';
import { ApiClientService } from '../shared/api-client.service';

/**
 * Provides customer support ticket creation, listing, replies, and closure operations.
 */
@Injectable({ providedIn: 'root' })
export class SupportTicketService {
  private readonly api = inject(ApiClientService);

  /**
   * Opens a new support ticket for the authenticated customer.
   *
   * @param form - Validated ticket creation payload
   * @returns Observable emitting the created support ticket DTO
   */
  createTicket(form: SupportTicketCreateForm): Observable<SupportTicketDto> {
    return this.api.post<SupportTicketDto, SupportTicketCreateForm>('/tickets', form);
  }

  /**
   * Lists paginated support tickets belonging to the authenticated customer.
   *
   * @param page - Zero-based page index
   * @param size - Page size
   * @returns Observable emitting paginated support ticket DTOs
   */
  listMyTickets(page = 0, size = 20): Observable<PageDto<SupportTicketDto>> {
    return this.api.get<PageDto<SupportTicketDto>>('/tickets', { page, size });
  }

  /**
   * Retrieves a single support ticket and its conversation thread.
   *
   * @param ticketId - Support ticket identifier
   * @returns Observable emitting the support ticket DTO with messages
   */
  getMyTicket(ticketId: number): Observable<SupportTicketDto> {
    return this.api.get<SupportTicketDto>(`/tickets/${ticketId}`);
  }

  /**
   * Posts a customer reply to an open support ticket.
   *
   * @param ticketId - Support ticket identifier
   * @param form - Validated reply message payload
   * @returns Observable emitting the updated support ticket DTO
   */
  replyToMyTicket(ticketId: number, form: SupportTicketMessageForm): Observable<SupportTicketDto> {
    return this.api.post<SupportTicketDto, SupportTicketMessageForm>(`/tickets/${ticketId}/messages`, form);
  }

  /**
   * Closes a customer's support ticket.
   *
   * @param ticketId - Support ticket identifier
   * @returns Observable emitting the closed support ticket DTO
   */
  closeMyTicket(ticketId: number): Observable<SupportTicketDto> {
    return this.api.patch<SupportTicketDto, Record<string, never>>(`/tickets/${ticketId}/close`, {});
  }
}
