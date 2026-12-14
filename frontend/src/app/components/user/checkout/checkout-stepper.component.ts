import { ChangeDetectionStrategy, Component, input } from '@angular/core';

@Component({
  selector: 'app-checkout-stepper', standalone: true,
  templateUrl: './checkout-stepper.component.html', styleUrl: './checkout-stepper.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CheckoutStepperComponent {
  readonly step = input.required<number>();
}
