/**
 * Inbound form payload for creating an order from the current cart.
 */
export interface OrderCreateForm {
  readonly addressId: number;
  readonly deliveryNotes?: string;
  readonly couponCode?: string;
  /** Product IDs and quantities only; backend reloads prices, tax, stock, and product state. */
  readonly items: readonly {
    readonly productId: number;
    readonly quantity: number;
  }[];
}
