import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import type { CartDto, OrderDto, OrderQuoteDto } from '../../../dto/shared';

@Component({
  selector: 'app-checkout-summary', standalone: true, imports: [CurrencyPipe, FormsModule, RouterLink],
  templateUrl: './checkout-summary.component.html', styleUrl: './checkout-summary.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CheckoutSummaryComponent {
  readonly cart = input<CartDto | null>(null);
  readonly cartLoading = input(false);
  readonly cartLoadError = input(false);
  readonly unavailable = input(false);
  readonly appliedQuote = input<OrderQuoteDto | null>(null);
  readonly couponLoading = input(false);
  readonly couponError = input<string | null>(null);
  readonly couponCodeInput = input('');
  readonly processing = input(false);
  readonly pendingOrder = input<OrderDto | null>(null);
  protected readonly expanded = signal(false);
  readonly couponCodeChange = output<string>();
  readonly retry = output<void>();
  readonly apply = output<void>();
  readonly remove = output<void>();
  readonly place = output<void>();
}
