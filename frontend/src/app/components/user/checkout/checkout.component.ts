import { CurrencyPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  HostListener,
  OnInit,
  ViewChild,
  inject,
  signal
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { IconComponent } from '../../shared/icon/icon.component';
import { Router, RouterLink } from '@angular/router';
import { finalize, switchMap } from 'rxjs';
import type {
  AddressDto,
  CardNetwork,
  CartDto,
  OrderDto,
  OrderQuoteDto,
  PaymentDto,
  PaymentConfigurationDto,
  PaymentMethod,
  RazorpayCheckoutDto,
  SimulatedPaymentOutcome
} from '../../../dto/shared';
import type { AddressCreateForm } from '../../../forms/user/address.form';
import type { PaymentConfirmForm, PaymentInitiateForm } from '../../../forms/user/payment.form';
import type { RazorpayPaymentVerifyForm } from '../../../dto/shared/order.dto';
import { ToastService } from '../../../services/shared/toast.service';
import { AddressService } from '../../../services/user/address.service';
import { CartService } from '../../../services/user/cart.service';
import { OrderService } from '../../../services/user/order.service';
import { PaymentService } from '../../../services/user/payment.service';
import { DemoModeService } from '../../../services/shared/demo-mode.service';
import { COD_MAX_ORDER_TOTAL } from '../../../config/store-policy';
import { CheckoutStepperComponent } from './checkout-stepper.component';
import { CheckoutSummaryComponent } from './checkout-summary.component';
import { CheckoutReviewStepComponent } from './checkout-review-step.component';

interface RazorpaySuccessResponse {
  readonly razorpay_payment_id: string;
  readonly razorpay_order_id: string;
  readonly razorpay_signature: string;
}

interface RazorpayOptions {
  readonly key: string;
  readonly amount: number;
  readonly currency: string;
  readonly name: string;
  readonly description?: string;
  readonly order_id: string;
  readonly method?: 'card' | 'upi' | 'netbanking';
  readonly bank?: string;
  readonly prefill?: { readonly name?: string; readonly email?: string; readonly contact?: string };
  readonly handler: (response: RazorpaySuccessResponse) => void;
  readonly modal: { readonly ondismiss: () => void };
}

interface RazorpayInstance {
  open(): void;
  on(event: 'payment.failed', handler: (response: { readonly error?: { readonly description?: string } }) => void): void;
}

declare global {
  interface Window {
    Razorpay?: new (options: RazorpayOptions) => RazorpayInstance;
  }
}

let razorpayScriptPromise: Promise<void> | undefined;

/**
 * Checkout flow combining delivery address management, payment method selection, and simulated 3DS/OTP gateway.
 */
@Component({
  selector: 'app-checkout',
  standalone: true,
  imports: [RouterLink, FormsModule, CurrencyPipe, IconComponent, CheckoutStepperComponent,
    CheckoutSummaryComponent, CheckoutReviewStepComponent],
  templateUrl: './checkout.component.html',
  styleUrl: './checkout.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class CheckoutComponent implements OnInit {
  protected readonly checkoutStep = signal(0);
  protected continueToPayment(): void {
    if (this.selectedAddressId()) this.checkoutStep.set(1);
  }
  protected continueToReview(): void { this.checkoutStep.set(2); }
  protected readonly codMaxOrderTotal = COD_MAX_ORDER_TOTAL;
  private readonly addressService = inject(AddressService);
  private readonly orderService = inject(OrderService);
  private readonly paymentService = inject(PaymentService);
  private readonly demoMode = inject(DemoModeService);
  private readonly toastService = inject(ToastService);
  private readonly router = inject(Router);
  private paymentDialogElement: HTMLElement | null = null;
  private returnFocusTarget: HTMLElement | null = null;

  protected readonly cartService = inject(CartService);
  protected readonly addresses = signal<readonly AddressDto[]>([]);
  protected readonly addressesLoading = signal(true);
  protected readonly addressesLoadError = signal(false);
  protected readonly savingAddress = signal(false);
  protected readonly selectedAddressId = signal<number | null>(null);
  protected selectedAddress(): AddressDto | undefined {
    return this.addresses().find(address => address.id === this.selectedAddressId());
  }
  protected readonly showAddressForm = signal<boolean>(false);
  protected readonly processing = signal<boolean>(false);
  protected readonly activePayment = signal<PaymentDto | null>(null);
  protected readonly gatewayError = signal<string | null>(null);
  protected readonly pendingOrder = signal<OrderDto | null>(null);
  protected readonly pendingRazorpayPayment = signal<PaymentDto | null>(null);
  protected readonly paymentConfiguration = signal<PaymentConfigurationDto | null>(null);
  protected readonly paymentConfigurationLoading = signal(true);
  protected readonly paymentConfigurationError = signal(false);
  protected readonly paymentDetailsError = signal<string | null>(null);
  protected readonly demoOtpAnnouncement = signal('');

  protected readonly paymentMethods: readonly PaymentMethod[] = ['CARD', 'UPI', 'NET_BANKING', 'COD'];
  protected paymentMethod: PaymentMethod = 'CARD';
  protected deliveryNotes = '';
  protected couponCodeInput = '';
  protected readonly appliedQuote = signal<OrderQuoteDto | null>(null);
  protected readonly couponLoading = signal(false);
  protected readonly couponError = signal<string | null>(null);

  protected cardLast4 = '';
  protected cardNetwork: CardNetwork = 'VISA';
  protected upiId = '';
  protected bankCode = 'HDFC';
  protected gatewayOtp = '';

  @ViewChild('paymentDialog')
  set paymentDialogRef(element: ElementRef<HTMLElement> | undefined) {
    if (element) {
      if (!this.returnFocusTarget && typeof document !== 'undefined') {
        this.returnFocusTarget = document.activeElement instanceof HTMLElement ? document.activeElement : null;
      }
      this.paymentDialogElement = element.nativeElement;
      queueMicrotask(() => this.focusInitialDialogControl());
    } else if (this.paymentDialogElement) {
      this.paymentDialogElement = null;
      const target = this.returnFocusTarget;
      this.returnFocusTarget = null;
      if (target?.isConnected) {
        target.focus();
      }
    }
  }

  protected newAddress: AddressCreateForm = {
    fullName: '',
    phone: '',
    line1: '',
    line2: '',
    city: '',
    state: '',
    postalCode: '',
    country: 'India',
    isDefault: true
  };

  /**
   * Loads saved delivery addresses and refreshes the shopping cart on initialization.
   */
  ngOnInit(): void {
    this.cartService.loadCart().subscribe({ error: () => undefined });
    this.loadAddresses();
    this.loadPaymentConfiguration();
  }

  /**
   * Saves a new delivery address and selects it for the current checkout.
   */
  protected saveAddress(): void {
    if (this.savingAddress()) return;
    this.savingAddress.set(true);
    this.addressService.createAddress(this.newAddress).pipe(
      finalize(() => this.savingAddress.set(false))
    ).subscribe({
      next: (created) => {
        this.addresses.update((list) => [created, ...list]);
        this.selectedAddressId.set(created.id);
        this.showAddressForm.set(false);
        this.toastService.showSuccess('Delivery address saved.');
      },
      error: (err: Error) => this.toastService.showError(err.message)
    });
  }

  protected retryAddresses(): void {
    this.loadAddresses();
  }

  protected retryPaymentConfiguration(): void {
    this.loadPaymentConfiguration();
  }

  protected retryCart(): void {
    this.cartService.loadCart().subscribe({ error: () => undefined });
  }

  protected hasUnavailableItems(cart: CartDto): boolean {
    return cart.items.some((item) => !item.inStock);
  }

  protected get razorpayEnabled(): boolean {
    return this.paymentConfiguration()?.razorpayEnabled === true;
  }

  protected get isDemoMode(): boolean {
    return this.demoMode.isEnabled(this.paymentConfiguration());
  }

  protected canPlaceOrder(cart: CartDto | null): boolean {
    if (this.processing() || this.paymentConfigurationLoading() || this.paymentConfigurationError()) return false;
    if (this.pendingOrder()) return true;
    if (!cart || cart.items.length === 0 || cart.items.some((item) => !item.inStock) || !this.selectedAddressId()) return false;
    if (this.addressesLoading() || this.addressesLoadError()) return false;
    if (this.razorpayEnabled || this.paymentMethod === 'COD') return true;
    // Keep the action available so click-time validation can explain and focus the invalid field.
    return true;
  }

  /**
   * Creates an order if needed and initiates a payment transaction with the simulated gateway.
   */
  /** Applies a promotional coupon code via the server-authoritative order quote API. */
  protected applyCoupon(): void {
    const code = this.couponCodeInput.trim().toUpperCase();
    this.couponError.set(null);
    if (!code) {
      this.couponError.set('Enter a coupon code.');
      return;
    }
    const items = (this.cartService.cart()?.items ?? []).map(({ productId, quantity }) => ({ productId, quantity }));
    if (items.length === 0) {
      return;
    }
    this.couponLoading.set(true);
    this.orderService.quoteOrder({ items, couponCode: code }).subscribe({
      next: (quote) => {
        this.couponLoading.set(false);
        this.appliedQuote.set(quote);
        this.couponCodeInput = quote.couponCode ?? code;
        this.toastService.showSuccess(`Coupon ${quote.couponCode} applied.`);
      },
      error: (err: Error) => {
        this.couponLoading.set(false);
        this.appliedQuote.set(null);
        this.couponError.set(err.message || 'Could not apply coupon.');
      }
    });
  }

  /** Removes the currently applied promotional coupon quote. */
  protected removeCoupon(): void {
    this.appliedQuote.set(null);
    this.couponCodeInput = '';
    this.couponError.set(null);
  }

  protected placeOrderAndPay(): void {
    const pendingProviderPayment = this.pendingRazorpayPayment();
    if (pendingProviderPayment) {
      this.openRazorpayCheckout(pendingProviderPayment);
      return;
    }

    const addressId = this.selectedAddressId();
    if (!addressId) {
      this.toastService.showWarning('Please select or add a delivery address.');
      return;
    }

    if (!this.paymentConfiguration() || this.paymentConfigurationError()) {
      this.toastService.showWarning('Payment options are still loading. Retry before placing your order.');
      return;
    }
    if (!this.razorpayEnabled && !this.validateSimulatorPaymentInput()) {
      return;
    }
    if (this.paymentMethod === 'COD' && (this.cartService.cart()?.grandTotal ?? 0) > COD_MAX_ORDER_TOTAL) {
      this.paymentDetailsError.set('Cash on Delivery is unavailable for orders above ₹50,000. Choose an online payment method.');
      return;
    }

    this.gatewayError.set(null);
    this.processing.set(true);

    const existingOrder = this.pendingOrder();
    if (existingOrder) {
      this.initiateGatewayPayment(existingOrder.id);
      return;
    }

    this.orderService
      .createOrder({
        addressId,
        deliveryNotes: this.deliveryNotes.trim() || undefined,
        couponCode: this.appliedQuote()?.couponCode || undefined,
        items: (this.cartService.cart()?.items ?? []).map(({ productId, quantity }) => ({ productId, quantity }))
      })
      .pipe(
        switchMap((order) => {
          this.pendingOrder.set(order);
          return this.paymentService.initiatePayment(this.buildInitiatePayload(order.id));
        })
      )
      .subscribe({
        next: (payment) => this.handlePaymentInitiated(payment),
        error: (err: Error) => {
          this.processing.set(false);
          this.toastService.showError(err.message);
        }
      });
  }

  /**
   * Populates the gateway OTP input with the visible development hint.
   */
  protected useDemoOtp(): void {
    const hint = this.activePayment()?.devOtpHint;
    if (hint) {
      this.gatewayOtp = hint;
      this.demoOtpAnnouncement.set('Demo OTP filled in the verification field.');
      queueMicrotask(() => document.getElementById('gw-otp')?.focus());
    }
  }

  /** Keeps keyboard focus inside the payment dialog and supports Escape to close it safely. */
  @HostListener('document:keydown', ['$event'])
  protected handlePaymentDialogKeydown(event: KeyboardEvent): void {
    const dialog = this.paymentDialogElement;
    if (!dialog || !this.activePayment()) {
      return;
    }
    if (event.key === 'Escape') {
      event.preventDefault();
      if (!this.processing()) {
        this.closeGatewayModal();
      }
      return;
    }
    if (event.key !== 'Tab') {
      return;
    }

    const focusable = Array.from(dialog.querySelectorAll<HTMLElement>(
      'a[href], button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'
    )).filter((element) => !element.hasAttribute('hidden') && element.getAttribute('aria-hidden') !== 'true');
    if (focusable.length === 0) {
      event.preventDefault();
      dialog.focus();
      return;
    }
    const first = focusable[0];
    const last = focusable[focusable.length - 1];
    if (event.shiftKey && (document.activeElement === first || document.activeElement === dialog)) {
      event.preventDefault();
      last.focus();
    } else if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault();
      first.focus();
    }
  }

  /**
   * Confirms the pending payment using either the entered 6-digit OTP or a simulated outcome.
   *
   * @param simulatedOutcome - Optional forced outcome for instant demo success or decline
   */
  protected confirmGatewayPayment(simulatedOutcome?: SimulatedPaymentOutcome): void {
    const payment = this.activePayment();
    if (!payment) {
      return;
    }

    this.gatewayError.set(null);
    const payload: PaymentConfirmForm = {
      transactionId: payment.transactionId,
      // Simulated success still validates the one-time code; auto-use only the explicit demo hint.
      // A simulated decline does not need an OTP because it cannot settle the order.
      otpCode: simulatedOutcome === 'FAILED'
        ? undefined
        : this.gatewayOtp.trim() || payment.devOtpHint || undefined,
      simulatedOutcome
    };

    this.processing.set(true);
    this.paymentService.confirmPayment(payload).subscribe({
      next: (result) => {
        this.processing.set(false);
        if (this.isSettled(result)) {
          this.completeOrder(result, 'Payment verified and order confirmed!');
        } else {
          this.activePayment.set(result);
          this.gatewayOtp = '';
          this.gatewayError.set(result.failureReason || 'Transaction declined by issuer bank.');
        }
      },
      error: (err: Error) => {
        this.processing.set(false);
        this.gatewayError.set(err.message);
      }
    });
  }

  /**
   * Closes the simulated payment gateway modal to allow switching payment methods.
   */
  protected closeGatewayModal(): void {
    if (this.processing()) {
      return;
    }
    this.activePayment.set(null);
    this.gatewayError.set(null);
    this.gatewayOtp = '';
  }

  private focusInitialDialogControl(): void {
    const dialog = this.paymentDialogElement;
    if (!dialog) {
      return;
    }
    const target = dialog.querySelector<HTMLElement>('#gw-otp')
      ?? dialog.querySelector<HTMLElement>('button:not([disabled]), input:not([disabled]), select:not([disabled])')
      ?? dialog;
    target.focus();
  }

  /** Starts a new transaction after a terminal simulated payment failure. */
  protected retryFailedPayment(): void {
    const payment = this.activePayment();
    const order = this.pendingOrder();
    if (!payment || payment.status !== 'FAILED' || !order || payment.orderId !== order.id) {
      return;
    }
    this.gatewayError.set(null);
    this.processing.set(true);
    this.initiateGatewayPayment(order.id);
  }

  private loadAddresses(): void {
    this.addressesLoading.set(true);
    this.addressesLoadError.set(false);
    this.addressService.listAddresses().subscribe({
      next: (list) => {
        this.addresses.set(list);
        const preferred = list.find((a) => a.isDefault) ?? list[0];
        if (preferred) {
          this.selectedAddressId.set(preferred.id);
        } else {
          this.showAddressForm.set(true);
        }
        this.addressesLoading.set(false);
      },
      error: () => {
        this.addressesLoading.set(false);
        this.addressesLoadError.set(true);
      }
    });
  }

  private loadPaymentConfiguration(): void {
    this.paymentConfigurationLoading.set(true);
    this.paymentConfigurationError.set(false);
    this.paymentService.getConfiguration().subscribe({
      next: (configuration) => {
        this.paymentConfiguration.set(configuration);
        this.paymentConfigurationLoading.set(false);
      },
      error: () => {
        this.paymentConfigurationLoading.set(false);
        this.paymentConfigurationError.set(true);
      }
    });
  }

  private isSimulatorPaymentInputValid(): boolean {
    switch (this.paymentMethod) {
      case 'CARD': return /^[0-9]{4}$/.test(this.cardLast4.trim());
      case 'UPI': return /^[A-Za-z0-9._-]{2,50}@[A-Za-z0-9.-]{2,50}$/.test(this.upiId.trim());
      case 'NET_BANKING': return /^[A-Za-z0-9_-]{2,30}$/.test(this.bankCode.trim());
      case 'COD': return true;
    }
  }

  private validateSimulatorPaymentInput(): boolean {
    this.paymentDetailsError.set(null);
    if (this.isSimulatorPaymentInputValid()) return true;
    this.paymentDetailsError.set(this.paymentMethod === 'CARD'
      ? 'Enter the last four digits of your test card.'
      : this.paymentMethod === 'UPI'
        ? 'Enter a valid UPI ID, such as name@bank.'
        : 'Select a valid bank.');
    const fieldId = this.paymentMethod === 'CARD' ? 'card-last4'
      : this.paymentMethod === 'UPI' ? 'upi-id' : 'bank-select';
    queueMicrotask(() => document.getElementById(fieldId)?.focus());
    return false;
  }

  private initiateGatewayPayment(orderId: number): void {
    this.paymentService.initiatePayment(this.buildInitiatePayload(orderId)).subscribe({
      next: (payment) => this.handlePaymentInitiated(payment),
      error: (err: Error) => {
        this.processing.set(false);
        this.toastService.showError(err.message);
      }
    });
  }

  private handlePaymentInitiated(payment: PaymentDto): void {
    this.processing.set(false);
    if (this.isSettled(payment)) {
      this.completeOrder(payment, 'Order placed successfully!');
      return;
    }

    if (payment.razorpayCheckout) {
      this.pendingRazorpayPayment.set(payment);
      this.activePayment.set(payment);
      this.openRazorpayCheckout(payment);
      return;
    }

    this.gatewayOtp = '';
    this.activePayment.set(payment);
  }

  private buildInitiatePayload(orderId: number): PaymentInitiateForm {
    const idempotencyKey = `pay-${orderId}-${crypto.randomUUID()}`;

    return {
      orderId,
      paymentMethod: this.paymentMethod,
      idempotencyKey,
      cardLast4: this.paymentMethod === 'CARD' && this.cardLast4 ? this.cardLast4.trim() : undefined,
      cardNetwork: this.paymentMethod === 'CARD' ? this.cardNetwork : undefined,
      upiId: this.paymentMethod === 'UPI' ? this.upiId.trim() : undefined,
      bankCode: this.paymentMethod === 'NET_BANKING' ? this.bankCode : undefined
    };
  }

  private isSettled(payment: PaymentDto): boolean {
    return payment.status === 'SUCCEEDED' || payment.status === 'COLLECTION_PENDING';
  }

  private completeOrder(payment: PaymentDto, message: string): void {
    this.processing.set(false);
    this.activePayment.set(null);
    this.pendingRazorpayPayment.set(null);
    this.cartService.resetLocalCart();
    this.toastService.showSuccess(message);
    void this.router.navigate(['/orders'], { queryParams: { highlightOrderId: payment.orderId } });
  }

  private openRazorpayCheckout(payment: PaymentDto): void {
    const checkout = payment.razorpayCheckout;
    if (!checkout) {
      this.gatewayError.set('Secure checkout details are unavailable. Please retry payment.');
      return;
    }

    this.processing.set(true);
    this.gatewayError.set(null);
    this.loadRazorpayScript()
      .then(() => {
        const Razorpay = window.Razorpay;
        if (!Razorpay) {
          throw new Error('Razorpay Checkout could not be loaded. Check your connection and retry.');
        }
        let checkoutResolved = false;
        const options = this.buildRazorpayOptions(checkout, (response) => {
          checkoutResolved = true;
          this.verifyRazorpayResult(payment, response);
        }, () => {
          if (!checkoutResolved) {
            this.reconcileRazorpayStatus(payment);
          }
        });
        this.processing.set(false);
        const instance = new Razorpay(options);
        instance.on('payment.failed', (response) => {
          this.reconcileRazorpayStatus(payment, response.error?.description || 'Razorpay could not complete this payment.');
        });
        instance.open();
      })
      .catch((err: Error) => {
        this.processing.set(false);
        this.gatewayError.set(err.message || 'Unable to open secure payment checkout.');
      });
  }

  private buildRazorpayOptions(
    checkout: RazorpayCheckoutDto,
    handler: (response: RazorpaySuccessResponse) => void,
    onDismiss: () => void
  ): RazorpayOptions {
    return {
      key: checkout.keyId,
      amount: checkout.amount,
      currency: checkout.currency,
      name: checkout.merchantName || 'Marketlane Retail',
      description: checkout.description,
      order_id: checkout.orderId,
      method: this.paymentMethod === 'CARD' ? 'card'
        : this.paymentMethod === 'UPI' ? 'upi'
          : this.paymentMethod === 'NET_BANKING' ? 'netbanking' : undefined,
      bank: this.paymentMethod === 'NET_BANKING' ? this.bankCode : undefined,
      prefill: {
        name: checkout.prefillName,
        email: checkout.prefillEmail,
        contact: checkout.prefillContact
      },
      handler,
      modal: { ondismiss: onDismiss }
    };
  }

  private verifyRazorpayResult(payment: PaymentDto, response: RazorpaySuccessResponse): void {
    const payload: RazorpayPaymentVerifyForm = {
      razorpayPaymentId: response.razorpay_payment_id,
      razorpayOrderId: response.razorpay_order_id,
      razorpaySignature: response.razorpay_signature
    };
    this.processing.set(true);
    this.paymentService.verifyRazorpayPayment(payload).subscribe({
      next: (verified) => {
        if (this.isSettled(verified)) {
          this.completeOrder(verified, 'Payment verified and order confirmed!');
        } else {
          this.processing.set(false);
          this.gatewayError.set(verified.failureReason || 'Payment is not confirmed yet. Please check your order status.');
        }
      },
      error: (err: Error) => {
        this.processing.set(false);
        this.reconcileRazorpayStatus(payment, err.message);
      }
    });
  }

  private reconcileRazorpayStatus(payment: PaymentDto, fallbackMessage?: string): void {
    this.paymentService.getPaymentStatus(payment.transactionId).subscribe({
      next: (status) => {
        if (this.isSettled(status)) {
          this.completeOrder(status, 'Payment verified and order confirmed!');
        } else {
          this.processing.set(false);
          this.gatewayError.set(status.failureReason || fallbackMessage || 'Payment was not confirmed. You can retry securely.');
        }
      },
      error: (err: Error) => {
        this.processing.set(false);
        this.gatewayError.set(`${fallbackMessage ? `${fallbackMessage} ` : ''}${err.message} You can retry payment from this page.`);
      }
    });
  }

  private loadRazorpayScript(): Promise<void> {
    if (window.Razorpay) {
      return Promise.resolve();
    }
    if (!razorpayScriptPromise) {
      razorpayScriptPromise = new Promise<void>((resolve, reject) => {
        const script = document.createElement('script');
        script.src = 'https://checkout.razorpay.com/v1/checkout.js';
        script.async = true;
        script.onload = () => window.Razorpay ? resolve() : reject(new Error('Razorpay Checkout failed to initialize.'));
        script.onerror = () => {
          razorpayScriptPromise = undefined;
          reject(new Error('Unable to load Razorpay Checkout. Check your connection and retry.'));
        };
        document.head.appendChild(script);
      });
    }
    return razorpayScriptPromise;
  }
}
