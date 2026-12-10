import { Injectable, computed, signal } from '@angular/core';
import type { CartMergeItemForm } from '../../forms/user/cart.form';

const GUEST_CART_KEY = 'amazon_mvp_guest_cart';
const MAX_LINE_QUANTITY = 20;
const MAX_LINES = 100;

interface StoredGuestCart {
  readonly mergeId: string;
  readonly items: readonly CartMergeItemForm[];
}

/** Persists a bounded anonymous cart and stable merge key so login retries remain idempotent. */
@Injectable({ providedIn: 'root' })
export class GuestCartService {
  private readonly _cart = signal<StoredGuestCart>(this.readCart());
  readonly items = computed(() => this._cart().items);
  readonly itemCount = computed(() => this.items().reduce((total, item) => total + item.quantity, 0));

  addItem(productId: number, quantity = 1): boolean {
    if (!Number.isSafeInteger(productId) || productId <= 0
      || !Number.isSafeInteger(quantity) || quantity <= 0 || quantity > MAX_LINE_QUANTITY) {
      return false;
    }
    const current = this._cart();
    const existing = current.items.find((item) => item.productId === productId);
    if (!existing && current.items.length >= MAX_LINES) {
      return false;
    }
    const nextQuantity = (existing?.quantity ?? 0) + quantity;
    if (nextQuantity > MAX_LINE_QUANTITY) {
      return false;
    }
    const items = existing
      ? current.items.map((item) => item.productId === productId ? { ...item, quantity: nextQuantity } : item)
      : [...current.items, { productId, quantity }];
    this.save({ ...current, items });
    return true;
  }

  /** Sets a guest line quantity using the same bounded range as the backend cart. */
  setQuantity(productId: number, quantity: number): boolean {
    if (!Number.isSafeInteger(productId) || productId <= 0 || !Number.isSafeInteger(quantity)
      || quantity <= 0 || quantity > MAX_LINE_QUANTITY) return false;
    const current = this._cart();
    if (!current.items.some((item) => item.productId === productId)) return false;
    this.save({ ...current, items: current.items.map((item) => item.productId === productId ? { productId, quantity } : item) });
    return true;
  }

  /** Removes a guest cart line. */
  removeItem(productId: number): void {
    const current = this._cart();
    this.save({ ...current, items: current.items.filter((item) => item.productId !== productId) });
  }

  mergeSnapshot(): StoredGuestCart | null {
    const cart = this._cart();
    return cart.items.length ? { mergeId: cart.mergeId, items: cart.items.map((item) => ({ ...item })) } : null;
  }

  clear(): void {
    this.save({ mergeId: crypto.randomUUID(), items: [] });
  }

  private save(cart: StoredGuestCart): void {
    this._cart.set(cart);
    try {
      localStorage.setItem(GUEST_CART_KEY, JSON.stringify(cart));
    } catch {
      // Keep the in-memory cart usable when browser storage is unavailable.
    }
  }

  private readCart(): StoredGuestCart {
    try {
      const parsed = JSON.parse(localStorage.getItem(GUEST_CART_KEY) ?? 'null') as Partial<StoredGuestCart> | null;
      const validItems = Array.isArray(parsed?.items)
        ? parsed.items.filter((item): item is CartMergeItemForm => Number.isSafeInteger(item?.productId)
          && item.productId > 0 && Number.isSafeInteger(item?.quantity)
          && item.quantity > 0 && item.quantity <= MAX_LINE_QUANTITY).slice(0, MAX_LINES)
        : [];
      const mergeId = typeof parsed?.mergeId === 'string' && /^[0-9a-f-]{36}$/i.test(parsed.mergeId)
        ? parsed.mergeId
        : crypto.randomUUID();
      return { mergeId, items: validItems };
    } catch {
      return { mergeId: crypto.randomUUID(), items: [] };
    }
  }
}
