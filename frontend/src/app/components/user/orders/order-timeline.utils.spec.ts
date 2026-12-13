import type { OrderDto } from '../../../dto/shared';
import { buildOrderTimeline } from './order-timeline.utils';

describe('buildOrderTimeline', () => {
  const order: OrderDto = {
    id: 1, orderNumber: 'TEST-1', subtotal: 0, cgstAmount: 0, sgstAmount: 0, igstAmount: 0,
    shippingFee: 0, grandTotal: 0, shippingFullName: 'Test customer', shippingPhone: '',
    shippingLine1: 'Example', shippingCity: 'Example', shippingState: 'Example',
    shippingPostalCode: '000000', shippingCountry: 'Example', items: [],
    status: 'SHIPPED', createdAt: '2026-01-01T00:00:00Z', shippedAt: '2026-01-03T00:00:00Z',
    timeline: [{ status: 'PAID', changedAt: '2026-01-02T00:00:00Z' }]
  };

  it('uses only available timestamps and leaves delivery pending', () => {
    const steps = buildOrderTimeline(order);
    expect(steps.map((step) => step.label)).toEqual(['Placed', 'Paid', 'Shipped', 'Delivered']);
    expect(steps.map((step) => step.completed)).toEqual([true, true, true, false]);
    expect(steps[1].date).toBe('2026-01-02T00:00:00Z');
    expect(steps[3].date).toBeUndefined();
  });

  it('replaces later stages when cancelled without inventing a cancellation date', () => {
    const steps = buildOrderTimeline({ ...order, status: 'CANCELLED' });
    expect(steps.map((step) => step.label)).toEqual(['Placed', 'Paid', 'Cancelled']);
    expect(steps[2].date).toBeUndefined();
  });

  it('uses a successful payment status without inventing a payment date', () => {
    const withoutPaymentEvent = { ...order, timeline: [] };
    const paid = buildOrderTimeline(withoutPaymentEvent, 'SUCCEEDED')[1];
    expect(paid.completed).toBeTrue();
    expect(paid.date).toBeUndefined();
    expect(buildOrderTimeline(withoutPaymentEvent, 'COLLECTED')[1].completed).toBeTrue();
  });
});
