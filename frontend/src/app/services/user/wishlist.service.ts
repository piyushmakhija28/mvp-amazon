import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, finalize, shareReplay, tap } from 'rxjs';
import type { CartDto, WishlistItemDto } from '../../dto/shared';
import type { WishlistItemCreateForm } from '../../forms/user/cart.form';
import { ApiClientService } from '../shared/api-client.service';
import { CartService } from './cart.service';

/**
 * Manages the authenticated user's saved wishlist items via Angular Signals.
 */
@Injectable({ providedIn: 'root' })
export class WishlistService {
  private readonly api = inject(ApiClientService);
  private readonly cartService = inject(CartService);

  private readonly _items = signal<readonly WishlistItemDto[]>([]);
  private readonly _loading = signal(false);
  private readonly _loadError = signal(false);
  private loadRequest: Observable<readonly WishlistItemDto[]> | null = null;

  /**
   * Read-only signal of the user's saved wishlist items.
   */
  readonly items = this._items.asReadonly();
  readonly loading = this._loading.asReadonly();
  readonly loadError = this._loadError.asReadonly();

  /**
   * Computed signal of the total number of saved wishlist items.
   */
  readonly wishlistCount = computed(() => this._items().length);

  /**
   * Loads the authenticated user's wishlist from the backend.
   *
   * @returns Observable emitting the wishlist items
   */
  loadWishlist(): Observable<readonly WishlistItemDto[]> {
    if (this.loadRequest) return this.loadRequest;
    this._loading.set(true);
    this._loadError.set(false);
    const request = this.api.get<readonly WishlistItemDto[]>('/wishlist').pipe(
      tap({
        next: (items) => this._items.set(items),
        error: () => this._loadError.set(true)
      }),
      finalize(() => {
        this._loading.set(false);
        this.loadRequest = null;
      }),
      shareReplay({ bufferSize: 1, refCount: true })
    );
    this.loadRequest = request;
    return request;
  }

  /**
   * Adds a product to the user's wishlist.
   *
   * @param productId - Product identifier to save
   * @returns Observable emitting the created wishlist item
   */
  addToWishlist(productId: number): Observable<WishlistItemDto> {
    this._loadError.set(false);
    return this.api
      .post<WishlistItemDto, WishlistItemCreateForm>('/wishlist', { productId })
      .pipe(tap((item) => this._items.update((list) => [item, ...list.filter((w) => w.product.id !== productId)])));
  }

  /**
   * Removes a product from the user's wishlist.
   *
   * @param productId - Product identifier to remove
   * @returns Observable completing when removed
   */
  removeFromWishlist(productId: number): Observable<void> {
    this._loadError.set(false);
    return this.api
      .delete<void>(`/wishlist/${productId}`)
      .pipe(tap(() => this._items.update((list) => list.filter((w) => w.product.id !== productId))));
  }

  /**
   * Moves a saved wishlist product into the shopping cart and updates both signals.
   *
   * @param productId - Product identifier to move
   * @returns Observable emitting the updated shopping cart DTO
   */
  moveToCart(productId: number): Observable<CartDto> {
    return this.api.post<CartDto, Record<string, never>>(`/wishlist/${productId}/move-to-cart`, {}).pipe(
      tap((cart) => {
        this._items.update((list) => list.filter((w) => w.product.id !== productId));
        this.cartService.setCartState(cart);
      })
    );
  }

  /**
   * Checks whether a given product ID is currently in the loaded wishlist.
   *
   * @param productId - Product identifier to check
   * @returns True if the product is in the wishlist
   */
  isInWishlist(productId: number): boolean {
    return this._items().some((item) => item.product.id === productId);
  }

  /**
   * Resets local wishlist state on sign-out without issuing an HTTP request.
   */
  resetLocalWishlist(): void {
    this._items.set([]);
    this._loading.set(false);
    this._loadError.set(false);
    this.loadRequest = null;
  }
}
