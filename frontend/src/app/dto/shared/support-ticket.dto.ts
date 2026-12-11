/**
 * Categorizes customer support and order issue tickets.
 */
export type SupportTicketCategory =
  | 'ORDER_ISSUE'
  | 'PAYMENT_ISSUE'
  | 'DELIVERY_DELAY'
  | 'PRODUCT_QUESTION'
  | 'GENERAL';

/**
 * Triage priority levels for customer support tickets.
 */
export type SupportTicketPriority = 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';

/**
 * Lifecycle statuses for customer support tickets.
 */
export type SupportTicketStatus =
  | 'OPEN'
  | 'IN_PROGRESS'
  | 'WAITING_ON_CUSTOMER'
  | 'RESOLVED'
  | 'CLOSED';

/**
 * Single message entry in a support ticket conversation thread.
 */
export interface SupportTicketMessageDto {
  readonly id: number;
  readonly senderUserId: number;
  readonly senderName: string;
  readonly senderRole: 'CUSTOMER' | 'ADMIN';
  readonly message: string;
  readonly createdAt: string;
}

/**
 * Customer support ticket and optional conversation thread DTO.
 */
export interface SupportTicketDto {
  readonly id: number;
  readonly ticketNumber: string;
  readonly userId: number;
  readonly customerName: string;
  readonly orderId?: number | null;
  readonly orderNumber?: string | null;
  readonly category: SupportTicketCategory;
  readonly priority: SupportTicketPriority;
  readonly status: SupportTicketStatus;
  readonly subject: string;
  readonly resolutionNote?: string | null;
  readonly assignedAdminName?: string | null;
  readonly resolvedAt?: string | null;
  readonly closedAt?: string | null;
  readonly createdAt: string;
  readonly updatedAt: string;
  readonly messages?: readonly SupportTicketMessageDto[] | null;
}
