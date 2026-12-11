/**
 * Allowed reason codes for administrative stock adjustments.
 */
export type InventoryAdjustmentReason =
  | 'RESTOCK'
  | 'DAMAGED'
  | 'SHRINKAGE'
  | 'RETURN_RESTOCK'
  | 'CORRECTION';

/**
 * Immutable inventory adjustment audit ledger entry returned by admin endpoints.
 */
export interface InventoryAdjustmentDto {
  readonly id: number;
  readonly productId: number;
  readonly productTitle: string;
  readonly sku: string;
  readonly actorUserId: number;
  readonly actorName: string;
  readonly reasonCode: InventoryAdjustmentReason;
  readonly quantityDelta: number;
  readonly previousQuantity: number;
  readonly newQuantity: number;
  readonly note?: string | null;
  readonly createdAt: string;
}

/**
 * Customer review representation for the administrative moderation queue.
 */
export interface AdminReviewDto {
  readonly id: number;
  readonly productId: number;
  readonly productTitle: string;
  readonly userId: number;
  readonly authorName: string;
  readonly rating: number;
  readonly title: string;
  readonly comment: string;
  readonly verifiedPurchase: boolean;
  readonly hidden: boolean;
  readonly moderationReason?: string | null;
  readonly moderatedAt?: string | null;
  readonly createdAt: string;
}
