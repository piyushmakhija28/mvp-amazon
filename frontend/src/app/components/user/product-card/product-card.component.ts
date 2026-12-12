import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import type { ProductSummaryDto } from '../../../dto/shared';
import { StarRatingComponent } from '../star-rating/star-rating.component';
import { IconComponent } from '../../shared/icon/icon.component';
import { LOW_STOCK_THRESHOLD } from '../../../config/store-policy';

/**
 * Catalog product card displaying imagery, pricing, availability, and quick actions.
 */
@Component({
  selector: 'app-product-card',
  standalone: true,
  imports: [RouterLink, CurrencyPipe, StarRatingComponent, IconComponent],
  templateUrl: './product-card.component.html',
  styleUrl: './product-card.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ProductCardComponent {
  /**
   * Product summary data rendered inside the card.
   */
  readonly product = input.required<ProductSummaryDto>();

  /**
   * Whether the product is currently saved in the user's wishlist.
   */
  readonly inWishlist = input<boolean>(false);

  /** True while the parent is waiting for the cart API to confirm this add. */
  readonly addingToCart = input<boolean>(false);

  /**
   * Emits the product ID when the user clicks Add to Cart.
   */
  readonly addToCart = output<number>();

  /**
   * Emits the product ID when the user toggles the wishlist heart button.
   */
  readonly toggleWishlist = output<number>();

  protected readonly failedImageUrl = signal<string | null>(null);

  /**
   * Emits an add-to-cart action for the current product.
   */
  protected onAddToCart(): void {
    this.addToCart.emit(this.product().id);
  }

  /**
   * Emits a wishlist toggle action for the current product.
   */
  protected onToggleWishlist(): void {
    this.toggleWishlist.emit(this.product().id);
  }

  protected handleImageError(): void {
    this.failedImageUrl.set(this.product().imageUrl ?? null);
  }

  protected hasComfortableStock(): boolean {
    return this.product().availableStockQuantity > LOW_STOCK_THRESHOLD;
  }

  protected hasAvailableStock(): boolean {
    return this.product().availableStockQuantity > 0;
  }
}
