import type { InventoryAdjustmentReason } from '../../dto/admin/admin-operations.dto';

/**
 * Request payload for recording a reason-coded inventory stock adjustment.
 */
export interface InventoryAdjustmentForm {
  readonly reasonCode: InventoryAdjustmentReason;
  readonly quantityDelta: number;
  readonly note?: string;
}

/**
 * Request payload for hiding or restoring a customer product review.
 */
export interface ReviewModerationForm {
  readonly hidden: boolean;
  readonly moderationReason?: string;
}
