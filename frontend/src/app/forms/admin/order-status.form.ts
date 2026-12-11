import type { OrderStatus } from '../../dto/shared/order.dto';

/**
 * Inbound form payload for updating an order's fulfillment status.
 */
export interface OrderStatusUpdateForm {
  readonly status: OrderStatus;
  readonly note?: string;
  readonly shippingCarrier?: string;
  readonly trackingNumber?: string;
  readonly trackingUrl?: string;
}
