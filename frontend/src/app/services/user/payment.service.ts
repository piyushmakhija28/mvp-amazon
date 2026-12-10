import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import type { PaymentConfigurationDto, PaymentDto } from '../../dto/shared';
import type { PaymentConfirmForm, PaymentInitiateForm, RazorpayPaymentVerifyForm } from '../../forms/user/payment.form';
import { ApiClientService } from '../shared/api-client.service';

/**
 * Communicates with the simulated payment gateway endpoints for Card, UPI, NetBanking, and COD.
 */
@Injectable({ providedIn: 'root' })
export class PaymentService {
  private readonly api = inject(ApiClientService);

  /** Reads non-secret provider mode so checkout asks only for fields the active flow uses. */
  getConfiguration(): Observable<PaymentConfigurationDto> {
    return this.api.get<PaymentConfigurationDto>('/payments/config');
  }

  /**
   * Initiates a payment transaction for an order with an idempotency key.
   *
   * @param form - Payment initiation details including method and masked instrument info
   * @returns Observable emitting the payment transaction DTO
   */
  initiatePayment(form: PaymentInitiateForm): Observable<PaymentDto> {
    return this.api.post<PaymentDto, PaymentInitiateForm>('/payments/initiate', form);
  }

  /**
   * Confirms a pending payment transaction with an OTP code or simulated outcome.
   *
   * @param form - Transaction identifier, OTP code, and optional simulation outcome
   * @returns Observable emitting the updated payment transaction DTO
   */
  confirmPayment(form: PaymentConfirmForm): Observable<PaymentDto> {
    return this.api.post<PaymentDto, PaymentConfirmForm>('/payments/confirm', form);
  }

  /** Verifies the Standard Checkout result on the server; client amount data is never submitted. */
  verifyRazorpayPayment(form: RazorpayPaymentVerifyForm): Observable<PaymentDto> {
    return this.api.post<PaymentDto, RazorpayPaymentVerifyForm>('/payments/verify/razorpay', form);
  }

  /**
   * Retrieves the current status of a payment transaction.
   *
   * @param transactionId - Payment transaction identifier
   * @returns Observable emitting the payment transaction DTO
   */
  getPaymentStatus(transactionId: string): Observable<PaymentDto> {
    return this.api.get<PaymentDto>(`/payments/${transactionId}`);
  }
}
