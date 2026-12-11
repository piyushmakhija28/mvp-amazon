import type {
  SupportTicketCategory,
  SupportTicketPriority,
  SupportTicketStatus
} from '../../dto/shared/support-ticket.dto';

/**
 * Request payload for opening a customer support ticket.
 */
export interface SupportTicketCreateForm {
  readonly orderId?: number;
  readonly category: SupportTicketCategory;
  readonly priority?: SupportTicketPriority;
  readonly subject: string;
  readonly message: string;
}

/**
 * Request payload for posting a reply to a support ticket thread.
 */
export interface SupportTicketMessageForm {
  readonly message: string;
}

/**
 * Administrative payload for updating support ticket status, priority, or resolution note.
 */
export interface SupportTicketAdminUpdateForm {
  readonly status?: SupportTicketStatus;
  readonly priority?: SupportTicketPriority;
  readonly resolutionNote?: string;
}
