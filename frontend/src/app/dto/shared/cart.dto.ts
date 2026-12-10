import type { ProductSummaryDto } from './product.dto';

/**
 * Individual line item in the authenticated user's shopping cart.
 */
export interface CartItemDto {
  readonly id: number;
  readonly productId: number;
  readonly title: string;
  readonly imageUrl?: string;
  readonly unitPrice: number;
  readonly quantity: number;
  readonly lineTotal: number;
  /** Current quantity the catalog can fulfill, after inventory reservations. */
  readonly availableStockQuantity: number;
  readonly inStock: boolean;
}

/**
 * Persistent shopping cart DTO with calculated subtotal, GST, and grand total.
 */
export interface CartDto {
  readonly id: number;
  readonly items: readonly CartItemDto[];
  readonly totalItems: number;
  readonly subtotal: number;
  readonly estimatedGst: number;
  readonly deliveryFee: number;
  readonly grandTotal: number;
}

/**
 * Saved wishlist item DTO pairing wishlist metadata with product summary.
 */
export interface WishlistItemDto {
  readonly id: number;
  readonly product: ProductSummaryDto;
  readonly addedAt: string;
}
