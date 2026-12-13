import { DemoModeService } from './demo-mode.service';
import type { PaymentConfigurationDto } from '../../dto/shared';

describe('DemoModeService', () => {
  it('enables demo helpers only when the API explicitly disables Razorpay', () => {
    const service = new DemoModeService();
    expect(service.isEnabled(null)).toBeFalse();
    expect(service.isEnabled({ razorpayEnabled: true } as PaymentConfigurationDto)).toBeFalse();
    expect(service.isEnabled({ razorpayEnabled: false } as PaymentConfigurationDto)).toBeTrue();
  });
});
