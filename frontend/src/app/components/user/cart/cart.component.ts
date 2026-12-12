import { CurrencyPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { IconComponent } from '../../shared/icon/icon.component';
import { FREE_DELIVERY_THRESHOLD } from '../../../constants/business-values';
import type { CartItemDto } from '../../../dto/shared';
import { ToastService } from '../../../services/shared/toast.service';
import { CartService } from '../../../services/user/cart.service';
import { WishlistService } from '../../../services/user/wishlist.service';

/**
 * Shopping cart and saved-for-later wishlist management page.
 */
@Component({
  selector: 'app-cart',
  standalone: true,
  imports: [RouterLink, CurrencyPipe, IconComponent],
  templateUrl: './cart.component.html',
  styleUrl: './cart.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class CartComponent implements OnInit {
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly toastService = inject(ToastService);

  protected readonly cartService = inject(CartService);
  protected readonly wishlistService = inject(WishlistService);
  protected readonly busyCartItems = signal<ReadonlySet<number>>(new Set());
  protected readonly busyWishlistItems = signal<ReadonlySet<number>>(new Set());
  private readonly maxLineQuantity = 20;

  /**
   * Loads the authenticated user's cart and wishlist on component initialization.
   */
  ngOnInit(): void {
    this.cartService.loadCart().subscribe({ error: () => undefined });
    this.wishlistService.loadWishlist().subscribe({ error: () => undefined });
    if (this.route.snapshot.queryParamMap.get('tab') === 'wishlist' && typeof document !== 'undefined') {
      requestAnimationFrame(() => document.getElementById('saved-items')?.scrollIntoView({ block: 'start' }));
    }
  }

  /** Retries fetching the authenticated cart after a network or server error. */
  protected retryCartLoad(): void {
    this.cartService.loadCart().subscribe({ error: () => undefined });
  }

  protected retryWishlistLoad(): void {
    this.wishlistService.loadWishlist().subscribe({ error: () => undefined });
  }

  protected isCartItemBusy(itemId: number): boolean {
    return this.busyCartItems().has(itemId);
  }

  protected isWishlistItemBusy(productId: number): boolean {
    return this.busyWishlistItems().has(productId);
  }

  protected canIncrease(item: CartItemDto): boolean {
    return item.inStock && item.quantity < Math.min(this.maxLineQuantity, item.availableStockQuantity);
  }

  protected cartHasUnavailableItems(items: readonly CartItemDto[]): boolean {
    return items.some((item) => !item.inStock);
  }

  protected freeDeliveryRemaining(subtotal: number): number {
    return Math.max(0, FREE_DELIVERY_THRESHOLD - subtotal);
  }

  /**
   * Adjusts a cart item's quantity or removes it when decremented below one.
   *
   * @param item - Cart line item to update
   * @param delta - Quantity adjustment (+1 or -1)
   */
  protected changeQuantity(item: CartItemDto, delta: number): void {
    if (this.isCartItemBusy(item.id)) {
      return;
    }
    const nextQty = item.quantity + delta;
    if (nextQty < 1) {
      return;
    }
    if (nextQty > Math.min(this.maxLineQuantity, item.availableStockQuantity)) {
      this.toastService.showWarning(`Only ${item.availableStockQuantity} unit(s) are available right now.`);
      return;
    }
    this.setBusy(this.busyCartItems, item.id, true);
    this.cartService.updateItem(item.id, { quantity: nextQty }).pipe(
      finalize(() => this.setBusy(this.busyCartItems, item.id, false))
    ).subscribe({
      error: (err: Error) => {
        this.toastService.showError(err.message);
        this.cartService.loadCart().subscribe({ error: () => undefined });
      }
    });
  }

  /**
   * Removes an item from the shopping cart.
   *
   * @param itemId - Cart line item identifier
   */
  protected removeItem(itemId: number): void {
    if (this.isCartItemBusy(itemId)) return;
    this.setBusy(this.busyCartItems, itemId, true);
    this.cartService.removeItem(itemId).pipe(
      finalize(() => this.setBusy(this.busyCartItems, itemId, false))
    ).subscribe({
      next: () => this.toastService.showInfo('Item removed from cart.'),
      error: (err: Error) => this.toastService.showError(err.message)
    });
  }

  /**
   * Saves a cart item to the wishlist and removes it from the active shopping cart.
   *
   * @param item - Cart line item to save for later
   */
  protected saveForLater(item: CartItemDto): void {
    if (this.isCartItemBusy(item.id)) return;
    this.setBusy(this.busyCartItems, item.id, true);
    this.cartService
      .saveForLater(item.id)
      .pipe(finalize(() => this.setBusy(this.busyCartItems, item.id, false)))
      .subscribe({
        next: () => {
          this.toastService.showSuccess('Saved for later in your wishlist.');
          this.wishlistService.loadWishlist().subscribe({
            error: () => this.toastService.showInfo('The item was saved. Refresh the wishlist to view it.')
          });
        },
        error: (err: Error) => this.toastService.showError(err.message)
      });
  }

  /**
   * Moves a wishlist product into the active shopping cart.
   *
   * @param productId - Product identifier to move
   */
  protected moveToCart(productId: number): void {
    if (this.isWishlistItemBusy(productId)) return;
    this.setBusy(this.busyWishlistItems, productId, true);
    this.wishlistService.moveToCart(productId).pipe(
      finalize(() => this.setBusy(this.busyWishlistItems, productId, false))
    ).subscribe({
      next: () => this.toastService.showSuccess('Moved to your shopping cart.'),
      error: (err: Error) => this.toastService.showError(err.message)
    });
  }

  /**
   * Removes a product from the saved wishlist.
   *
   * @param productId - Product identifier to remove
   */
  protected removeFromWishlist(productId: number): void {
    if (this.isWishlistItemBusy(productId)) return;
    this.setBusy(this.busyWishlistItems, productId, true);
    this.wishlistService.removeFromWishlist(productId).pipe(
      finalize(() => this.setBusy(this.busyWishlistItems, productId, false))
    ).subscribe({
      next: () => this.toastService.showInfo('Removed from wishlist.'),
      error: (err: Error) => this.toastService.showError(err.message)
    });
  }

  private setBusy(target: typeof this.busyCartItems, id: number, busy: boolean): void {
    target.update((current) => {
      const next = new Set(current);
      if (busy) next.add(id);
      else next.delete(id);
      return next;
    });
  }

  /**
   * Navigates to the checkout flow.
   */
  protected proceedToCheckout(): void {
    void this.router.navigate(['/checkout']);
  }
}
