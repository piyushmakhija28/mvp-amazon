import type { OrderDto, OrderStatus, PaymentStatus } from '../../../dto/shared';

export interface OrderTimelineStep {
  readonly label: 'Placed' | 'Paid' | 'Shipped' | 'Delivered' | 'Cancelled';
  readonly completed: boolean;
  readonly date?: string;
}

export function buildOrderTimeline(order: OrderDto, paymentStatus?: PaymentStatus): readonly OrderTimelineStep[] {
  const eventDate = (status: OrderStatus): string | undefined =>
    order.timeline.find((event) => event.status === status)?.changedAt;
  const paid = eventDate('PAID');
  const shipped = order.shippedAt ?? eventDate('SHIPPED');
  const delivered = order.deliveredAt ?? eventDate('DELIVERED');
  const steps: OrderTimelineStep[] = [
    { label: 'Placed', completed: true, date: eventDate('PLACED') ?? order.createdAt },
    { label: 'Paid', completed: Boolean(paid) || order.status === 'PAID'
      || paymentStatus === 'SUCCEEDED' || paymentStatus === 'COLLECTED', date: paid }
  ];
  if (order.status === 'CANCELLED') {
    return [...steps.filter((step) => step.completed), { label: 'Cancelled', completed: true, date: eventDate('CANCELLED') }];
  }
  return [
    ...steps,
    { label: 'Shipped', completed: Boolean(shipped) || order.status === 'SHIPPED' || order.status === 'DELIVERED', date: shipped },
    { label: 'Delivered', completed: Boolean(delivered) || order.status === 'DELIVERED', date: delivered }
  ];
}
