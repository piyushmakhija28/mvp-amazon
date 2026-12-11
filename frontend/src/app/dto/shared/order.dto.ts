/**
 * Customer shipping or billing address DTO.
 */
export interface AddressDto {
  readonly id: number;
  readonly fullName: string;
  readonly phone: string;
  readonly line1: string;
  readonly line2?: string;
  readonly landmark?: string;
  readonly city: string;
  readonly state: string;
  readonly postalCode: string;
  readonly country: string;
  readonly isDefault: boolean;
}

/**
 * Order lifecycle status values.
 */
export type OrderStatus =
  | 'PLACED'
  | 'PAYMENT_PENDING'
  | 'PAID'
  | 'CONFIRMED'
  | 'SHIPPED'
  | 'DELIVERED'
  | 'CANCELLED';

/**
 * Individual line item in a placed order.
 */
export interface OrderItemDto {
  readonly id: number;
  readonly productId: number;
  readonly productTitle: string;
  readonly sku: string;
  readonly imageUrl?: string;
  readonly quantity: number;
  readonly unitPrice: number;
  readonly gstAmount: number;
  readonly lineTotal: number;
}

/**
 * Historical status transition entry in an order's timeline.
 */
export interface OrderTimelineDto {
  readonly status: OrderStatus;
  readonly note?: string;
  readonly changedAt: string;
}

/**
 * Compact order summary DTO for order history and admin order lists.
 */
export interface OrderSummaryDto {
  readonly id: number;
  readonly orderNumber: string;
  readonly status: OrderStatus;
  readonly itemCount: number;
  readonly grandTotal: number;
  readonly couponCode?: string;
  readonly discountAmount?: number;
  readonly createdAt: string;
  readonly paymentMethod?: PaymentMethod;
  readonly paymentStatus?: PaymentStatus;
  /** Customer display name included in administrator order summaries. */
  readonly customerName?: string;
  /** First line's snapshotted product title and image for compact admin previews. */
  readonly primaryItemTitle?: string;
  readonly primaryItemImageUrl?: string;
  readonly shippingCarrier?: string;
  readonly trackingNumber?: string;
  readonly trackingUrl?: string;
  readonly shippedAt?: string;
  readonly deliveredAt?: string;
}

/** Persisted audit data for administrator-recorded COD cash collection. */
export interface CodCollectionDto {
  readonly orderId: number;
  readonly orderNumber: string;
  readonly transactionId: string;
  readonly amount: number;
  readonly currency: string;
  readonly collectedByUserId: number;
  readonly collectedByName: string;
  readonly collectedByEmail: string;
  readonly collectedAt: string;
  readonly reference?: string;
}

/**
 * Full order detail DTO including GST breakdown, shipping snapshot, items, and timeline.
 */
export interface OrderDto {
  readonly id: number;
  readonly orderNumber: string;
  readonly status: OrderStatus;
  readonly subtotal: number;
  readonly cgstAmount: number;
  readonly sgstAmount: number;
  readonly igstAmount: number;
  readonly shippingFee: number;
  readonly grandTotal: number;
  readonly couponCode?: string;
  readonly discountAmount?: number;
  readonly shippingFullName: string;
  readonly shippingPhone: string;
  readonly shippingLine1: string;
  readonly shippingLine2?: string;
  readonly shippingCity: string;
  readonly shippingState: string;
  readonly shippingPostalCode: string;
  readonly shippingCountry: string;
  readonly deliveryNotes?: string;
  readonly statusNote?: string;
  readonly invoiceNumber?: string;
  readonly shippingCarrier?: string;
  readonly trackingNumber?: string;
  readonly trackingUrl?: string;
  readonly shippedAt?: string;
  readonly deliveredAt?: string;
  readonly items: readonly OrderItemDto[];
  readonly timeline: readonly OrderTimelineDto[];
  readonly createdAt: string;
}

/**
 * Customer-visible transactional order or shipment notification.
 */
export interface OrderNotificationDto {
  readonly id: number;
  readonly orderId: number;
  readonly orderNumber: string;
  readonly eventType: string;
  readonly subject: string;
  readonly message: string;
  readonly status: string;
  readonly createdAt: string;
}

/** Supported promotional discount calculation strategies. */
export type DiscountType = 'PERCENTAGE' | 'FIXED';

/** Promotional coupon DTO for administrator management. */
export interface CouponDto {
  readonly id: number;
  readonly code: string;
  readonly description: string;
  readonly discountType: DiscountType;
  readonly discountValue: number;
  readonly maxDiscountAmount?: number;
  readonly minOrderSubtotal: number;
  readonly usageLimit?: number;
  readonly usedCount: number;
  readonly validFrom: string;
  readonly validUntil: string;
  readonly active: boolean;
  readonly createdAt: string;
}

/** Server-authoritative checkout quote detailing discount and payable total. */
export interface OrderQuoteDto {
  readonly subtotal: number;
  readonly gstAmount: number;
  readonly shippingFee: number;
  readonly couponCode?: string;
  readonly couponDescription?: string;
  readonly discountAmount: number;
  readonly grandTotal: number;
}

/** Supported customer return resolution types. */
export type ReturnType = 'REFUND' | 'EXCHANGE';

/** Return request lifecycle status values. */
export type ReturnStatus =
  | 'REQUESTED'
  | 'APPROVED'
  | 'DECLINED'
  | 'RECEIVED'
  | 'REFUNDED'
  | 'EXCHANGED'
  | 'CANCELLED';

/** Individual returned line item DTO. */
export interface ReturnRequestItemDto {
  readonly orderItemId: number;
  readonly productId: number;
  readonly productTitle: string;
  readonly sku: string;
  readonly quantity: number;
  readonly refundAmount: number;
}

/** Customer return or exchange request DTO. */
export interface ReturnRequestDto {
  readonly id: number;
  readonly returnNumber: string;
  readonly orderId: number;
  readonly orderNumber: string;
  readonly customerName: string;
  readonly returnType: ReturnType;
  readonly status: ReturnStatus;
  readonly reason: string;
  readonly adminNote?: string;
  readonly refundAmount: number;
  readonly restocked: boolean;
  readonly items: readonly ReturnRequestItemDto[];
  readonly reviewedAt?: string;
  readonly receivedAt?: string;
  readonly completedAt?: string;
  readonly createdAt: string;
}

/**
 * Supported payment methods in the simulated payment gateway.
 */
export type PaymentMethod = 'CARD' | 'UPI' | 'NET_BANKING' | 'COD';

/** Non-secret payment mode returned by the backend before checkout begins. */
export interface PaymentConfigurationDto {
  readonly razorpayEnabled: boolean;
}

/**
 * Payment transaction status values.
 */
export type PaymentStatus =
  | 'INITIATED'
  | 'OTP_REQUIRED'
  | 'SUCCEEDED'
  | 'FAILED'
  | 'REFUND_INITIATED'
  | 'REFUNDED'
  | 'RECONCILIATION'
  | 'COLLECTION_PENDING'
  | 'COLLECTED'
  | 'CANCELLED';

/** Server-created Razorpay Standard Checkout parameters (amount is in paise). */
export interface RazorpayCheckoutDto {
  readonly keyId: string;
  readonly orderId: string;
  readonly amount: number;
  readonly currency: 'INR';
  readonly merchantName?: string;
  readonly description?: string;
  readonly prefillName?: string;
  readonly prefillEmail?: string;
  readonly prefillContact?: string;
}

/** Fields returned by Razorpay Checkout and verified by the application server. */
export interface RazorpayPaymentVerifyForm {
  readonly razorpayPaymentId: string;
  readonly razorpayOrderId: string;
  readonly razorpaySignature: string;
}

/**
 * Simulated payment outcome options for demo/QA testing.
 */
export type SimulatedPaymentOutcome =
  | 'SUCCESS'
  | 'FAILED';

/**
 * Supported card network identifiers.
 */
export type CardNetwork = 'VISA' | 'MASTERCARD' | 'RUPAY' | 'AMEX';

/**
 * Payment transaction status and metadata DTO.
 */
export interface PaymentDto {
  readonly transactionId: string;
  readonly orderId: number;
  readonly paymentMethod: PaymentMethod;
  readonly status: PaymentStatus;
  readonly amount: number;
  readonly currency: string;
  readonly maskedInstrument?: string;
  readonly requiresOtp: boolean;
  readonly razorpayCheckout?: RazorpayCheckoutDto;
  readonly devOtpHint?: string;
  readonly failureReason?: string;
  readonly processedAt?: string;
}

/**
 * Structured GST invoice metadata DTO.
 */
export interface InvoiceDto {
  readonly invoiceNumber: string;
  readonly orderId: number;
  readonly orderNumber: string;
  readonly gstin: string;
  readonly subtotal: number;
  readonly cgstAmount: number;
  readonly sgstAmount: number;
  readonly grandTotal: number;
  readonly issuedAt: string;
  readonly downloadUrl: string;
}
