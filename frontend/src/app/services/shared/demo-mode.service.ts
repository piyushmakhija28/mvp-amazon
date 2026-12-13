import { Injectable } from '@angular/core';
import type { PaymentConfigurationDto } from '../../dto/shared';

@Injectable({ providedIn: 'root' })
export class DemoModeService {
  isEnabled(configuration: PaymentConfigurationDto | null): boolean {
    return configuration?.razorpayEnabled === false;
  }
}
