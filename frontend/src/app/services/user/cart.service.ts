import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, finalize, shareReplay, tap } from 'rxjs';
import type { CartDto } from '../../dto/shared';
import type { CartItemCreateForm, CartItemUpdateForm, CartMergeForm } from '../../forms/user/cart.form';
import { ApiClientService } from '../shared/api-client.service';

/**
 * Manages the authenticated customer's persistent shopping cart via Angular Signals.
 */
@Injectable({ providedIn: 'root' })
export class CartService {
  private readonly api = inject(ApiClientService);

  private readonly _cart = signal<CartDto | null>(null);
  private readonly _cartLoading = signal(false);
  private readonly _cartLoadError = signal(false);
  private cartLoadRequest: Observable<CartDto> | null = null;

  /**
   * Read-only signal of the current shopping cart state.
   */
  readonly cart = this._cart.asReadonly();

  /** Read-only indicator for an in-flight cart fetch. */
  readonly cartLoading = this._cartLoading.asReadonly();

  /** Read-only indicator that the most recent cart fetch failed. */
  readonly cartLoadError = this._cartLoadError.asReadonly();

  /**
   * Computed signal of the total item count in the shopping cart.
   */
  readonly itemCount = computed(() => this._cart()?.totalItems ?? 0);

  /**
   * Fetches the authenticated user's cart from the backend.
   *
   * @returns Observable emitting the current cart DTO
   */
  loadCart(): Observable<CartDto> {
    if (this.cartLoadRequest) {
      return this.cartLoadRequest;
    }

    this._cartLoading.set(true);
    this._cartLoadError.set(false);
    const request = this.api.get<CartDto>('/cart').pipe(
      tap({
        next: (cart) => this.setLoadedCart(cart),
        error: () => this._cartLoadError.set(true)
      }),
      finalize(() => {
        this._cartLoading.set(false);
        this.cartLoadRequest = null;
      }),
      shareReplay({ bufferSize: 1, refCount: true })
    );
    this.cartLoadRequest = request;
    return request;
  }

  /**
   * Adds a product to the shopping cart or increments its quantity.
   *
   * @param form - Product identifier and desired quantity
   * @returns Observable emitting the updated cart DTO
   */
  addItem(form: CartItemCreateForm): Observable<CartDto> {
    return this.api
      .post<CartDto, CartItemCreateForm>('/cart/items', form)
      .pipe(tap((cart) => this.setLoadedCart(cart)));
  }

  /**
   * Merges guest cart lines into the authenticated user's persistent cart.
   *
   * @param form - Guest cart lines
   * @returns Observable emitting the merged cart
   */
  mergeGuestCart(form: CartMergeForm): Observable<CartDto> {
    return this.api.post<CartDto, CartMergeForm>('/cart/merge', form)
      .pipe(tap((cart) => this.setLoadedCart(cart)));
  }

  /**
   * Moves a cart line to the wishlist for later purchase.
   *
   * @param itemId - Cart line identifier
   * @returns Observable emitting the updated cart
   */
  saveForLater(itemId: number): Observable<CartDto> {
    return this.api.post<CartDto, void>(`/cart/save-for-later/${itemId}`, undefined)
      .pipe(tap((cart) => this.setLoadedCart(cart)));
  }

  /**
   * Updates the quantity of an existing cart line item.
   *
   * @param itemId - Cart line item identifier
   * @param form - Updated quantity payload
   * @returns Observable emitting the updated cart DTO
   */
  updateItem(itemId: number, form: CartItemUpdateForm): Observable<CartDto> {
    return this.api
      .put<CartDto, CartItemUpdateForm>(`/cart/items/${itemId}`, form)
      .pipe(tap((cart) => this.setLoadedCart(cart)));
  }

  /**
   * Removes a specific line item from the shopping cart.
   *
   * @param itemId - Cart line item identifier
   * @returns Observable emitting the updated cart DTO
   */
  removeItem(itemId: number): Observable<CartDto> {
    return this.api.delete<CartDto>(`/cart/items/${itemId}`).pipe(tap((cart) => this.setLoadedCart(cart)));
  }

  /**
   * Clears all items from the authenticated user's shopping cart.
   *
   * @returns Observable completing when cleared
   */
  clearCart(): Observable<void> {
    return this.api.delete<void>('/cart').pipe(tap(() => {
      const cart = this._cart();
      if (!cart) {
        this.resetLocalCart();
        return;
      }
      this.setLoadedCart({
        ...cart,
        items: [],
        totalItems: 0,
        subtotal: 0,
        estimatedGst: 0,
        deliveryFee: 0,
        grandTotal: 0
      });
    }));
  }

  /**
   * Synchronizes the local cart signal after an external mutation such as moving from wishlist.
   *
   * @param cart - Updated cart DTO
   */
  setCartState(cart: CartDto): void {
    this.setLoadedCart(cart);
  }

  /**
   * Resets local cart state on sign-out without issuing an HTTP request.
   */
  resetLocalCart(): void {
    this._cart.set(null);
    this._cartLoading.set(false);
    this._cartLoadError.set(false);
  }

  private setLoadedCart(cart: CartDto): void {
    this._cart.set(cart);
    this._cartLoadError.set(false);
  }
}
