/**
 * Inbound form payload for adding a product to the shopping cart.
 */
export interface CartItemCreateForm {
  readonly productId: number;
  readonly quantity: number;
}

/**
 * Inbound form payload for updating the quantity of a cart item.
 */
export interface CartItemUpdateForm {
  readonly quantity: number;
}

/**
 * Guest cart item submitted for merge into the authenticated cart.
 */
export interface CartMergeItemForm {
  readonly productId: number;
  readonly quantity: number;
}

/**
 * Guest cart payload to merge after customer authentication.
 */
export interface CartMergeForm {
  readonly mergeId: string;
  readonly items: readonly CartMergeItemForm[];
}

/**
 * Inbound form payload for adding a product to the wishlist.
 */
export interface WishlistItemCreateForm {
  readonly productId: number;
}
