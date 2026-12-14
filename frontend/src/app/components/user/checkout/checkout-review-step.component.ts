import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import type { AddressDto, CartDto, PaymentMethod } from '../../../dto/shared';

@Component({
  selector: 'app-checkout-review-step', standalone: true, imports: [CurrencyPipe],
  templateUrl: './checkout-review-step.component.html',
  styleUrl: './checkout-review-step.component.scss', changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CheckoutReviewStepComponent {
  readonly cart = input<CartDto | null>(null);
  readonly address = input<AddressDto | undefined>();
  readonly notes = input('');
  readonly method = input<PaymentMethod>('CARD');
  readonly cardLast4 = input('');
  readonly canPlace = input(false);
  readonly processing = input(false);
  readonly edit = output<number>();
  readonly place = output<void>();
}
