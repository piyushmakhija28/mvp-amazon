import type { OrderStatus } from '../../dto/shared';

export function orderStatusOptions(current: OrderStatus): readonly OrderStatus[] {
  switch (current) {
    case 'PLACED': return ['PLACED', 'PAYMENT_PENDING', 'CANCELLED'];
    case 'PAYMENT_PENDING': return ['PAYMENT_PENDING', 'CANCELLED'];
    case 'PAID': return ['PAID', 'CONFIRMED', 'CANCELLED'];
    case 'CONFIRMED': return ['CONFIRMED', 'SHIPPED', 'CANCELLED'];
    case 'SHIPPED': return ['SHIPPED', 'DELIVERED'];
    case 'DELIVERED': return ['DELIVERED'];
    case 'CANCELLED': return ['CANCELLED'];
  }
}

export function revenueBarHeight(capturedRevenue: number, series: readonly { readonly capturedRevenue: number }[]): number {
  const maxRevenue = Math.max(0, ...series.map((point) => point.capturedRevenue));
  if (maxRevenue <= 0 || !Number.isFinite(capturedRevenue)) return 0;
  return Math.min(100, Math.max(0, (capturedRevenue / maxRevenue) * 100));
}
