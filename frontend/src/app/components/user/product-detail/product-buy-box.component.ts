import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import type { ProductDto } from '../../../dto/shared';
import { IconComponent } from '../../shared/icon/icon.component';
import { StarRatingComponent } from '../star-rating/star-rating.component';

@Component({
  selector: 'app-product-buy-box',
  standalone: true,
  imports: [CurrencyPipe, FormsModule, RouterLink, IconComponent, StarRatingComponent],
  templateUrl: './product-buy-box.component.html',
  styleUrl: './product-buy-box.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ProductBuyBoxComponent {
  readonly product = input.required<ProductDto>();
  readonly quantity = input.required<number>();
  readonly maxQuantity = input.required<number>();
  readonly inStock = input.required<boolean>();
  readonly comfortableStock = input.required<boolean>();
  readonly adding = input.required<boolean>();
  readonly saved = input.required<boolean>();
  readonly quantityChange = output<number>();
  readonly quantityStep = output<number>();
  readonly quantityBlur = output<void>();
  readonly reviewsRequested = output<void>();
  readonly purchase = output<boolean>();
  readonly toggleSaved = output<void>();
}
