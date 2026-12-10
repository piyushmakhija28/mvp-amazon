import type {
  CardNetwork,
  PaymentMethod,
  SimulatedPaymentOutcome
} from '../../dto/shared/order.dto';

export type { RazorpayPaymentVerifyForm } from '../../dto/shared/order.dto';

/**
 * Inbound form payload for initiating a payment transaction.
 */
export interface PaymentInitiateForm {
  readonly orderId: number;
  readonly paymentMethod: PaymentMethod;
  readonly idempotencyKey: string;
  readonly cardLast4?: string;
  readonly cardNetwork?: CardNetwork;
  readonly upiId?: string;
  readonly bankCode?: string;
}

/**
 * Inbound form payload for confirming a simulated payment with OTP or test outcome.
 */
export interface PaymentConfirmForm {
  readonly transactionId: string;
  readonly otpCode?: string;
  readonly simulatedOutcome?: SimulatedPaymentOutcome;
}

