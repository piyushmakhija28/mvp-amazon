import type { DiscountType } from '../../dto/shared/order.dto';

/** Inbound form payload for creating or updating a catalog category. */
export interface CategoryForm {
  readonly name: string;
  readonly slug?: string;
  readonly description?: string;
  readonly displayOrder?: number;
  readonly active?: boolean;
}

/** Inbound form payload for creating or updating a promotional coupon. */
export interface CouponForm {
  readonly code: string;
  readonly description: string;
  readonly discountType: DiscountType;
  readonly discountValue: number;
  readonly maxDiscountAmount?: number;
  readonly minOrderSubtotal?: number;
  readonly usageLimit?: number;
  readonly validFrom: string;
  readonly validUntil: string;
  readonly active?: boolean;
}

/** Inbound form payload for requesting a server-authoritative checkout quote. */
export interface OrderQuoteForm {
  readonly items: readonly {
    readonly productId: number;
    readonly quantity: number;
  }[];
  readonly couponCode?: string;
}
