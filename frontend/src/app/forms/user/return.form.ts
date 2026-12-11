import type { ReturnStatus, ReturnType } from '../../dto/shared/order.dto';

/** Inbound form payload for submitting a customer return or exchange request. */
export interface ReturnRequestCreateForm {
  readonly returnType: ReturnType;
  readonly reason: string;
  readonly items: readonly {
    readonly orderItemId: number;
    readonly quantity: number;
  }[];
}

/** Inbound form payload for administrative return lifecycle decisions. */
export interface ReturnDecisionForm {
  readonly status: ReturnStatus;
  readonly adminNote?: string;
  readonly restock?: boolean;
}
