import { orderStatusOptions, revenueBarHeight } from './admin-workspace.utils';

describe('admin workspace helpers', () => {
  it('offers only valid next order statuses', () => {
    expect(orderStatusOptions('CONFIRMED')).toEqual(['CONFIRMED', 'SHIPPED', 'CANCELLED']);
    expect(orderStatusOptions('DELIVERED')).toEqual(['DELIVERED']);
  });

  it('scales revenue bars safely against the maximum', () => {
    const series = [{ capturedRevenue: 20 }, { capturedRevenue: 40 }];
    expect(revenueBarHeight(20, series)).toBe(50);
    expect(revenueBarHeight(-5, series)).toBe(0);
    expect(revenueBarHeight(Number.NaN, series)).toBe(0);
    expect(revenueBarHeight(5, [])).toBe(0);
  });
});
