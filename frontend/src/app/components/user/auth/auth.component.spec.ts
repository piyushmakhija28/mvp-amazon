import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of } from 'rxjs';
import type { CartDto } from '../../../dto/shared';
import { AuthComponent } from './auth.component';
import { AuthService } from '../../../services/user/auth.service';
import { CartService } from '../../../services/user/cart.service';
import { GuestCartService } from '../../../services/user/guest-cart.service';
import { WishlistService } from '../../../services/user/wishlist.service';
import { ToastService } from '../../../services/shared/toast.service';
import { PaymentService } from '../../../services/user/payment.service';

describe('AuthComponent accessible account entry', () => {
  const authApi = jasmine.createSpyObj<AuthService>('AuthService', [
    'login',
    'signUp',
    'verify2fa',
    'resend2fa',
    'forgotPassword',
    'resetPassword',
    'isAdmin'
  ]);
  const cartApi = jasmine.createSpyObj<CartService>('CartService', ['loadCart', 'mergeGuestCart']);
  const guestCartApi = jasmine.createSpyObj<GuestCartService>('GuestCartService', ['mergeSnapshot', 'clear']);
  const wishlistApi = jasmine.createSpyObj<WishlistService>('WishlistService', ['loadWishlist']);
  const toast = jasmine.createSpyObj<ToastService>('ToastService', ['showSuccess', 'showInfo', 'showError']);

  beforeEach(async () => {
    authApi.login.calls.reset();
    authApi.signUp.calls.reset();
    authApi.verify2fa.calls.reset();
    authApi.resend2fa.calls.reset();
    authApi.forgotPassword.calls.reset();
    authApi.resetPassword.calls.reset();
    authApi.isAdmin.calls.reset();
    cartApi.loadCart.calls.reset();
    cartApi.mergeGuestCart.calls.reset();
    guestCartApi.mergeSnapshot.calls.reset();
    guestCartApi.clear.calls.reset();
    wishlistApi.loadWishlist.calls.reset();
    toast.showSuccess.calls.reset();
    toast.showInfo.calls.reset();
    toast.showError.calls.reset();
    authApi.login.and.returnValue(of({ requires2fa: true, challengeId: 'challenge-1', maskedDestination: 'a***@example.test', expiresInSeconds: 300, devOtpHint: '123456' }));
    authApi.signUp.and.returnValue(of({ id: 1, fullName: 'Alex Buyer', email: 'alex@example.test', role: 'CUSTOMER', twoFactorEnabled: true, enabled: true, createdAt: '2026-12-10T00:00:00Z' }));
    authApi.verify2fa.and.returnValue(of({ accessToken: 'access', refreshToken: 'refresh', tokenType: 'Bearer', expiresInSeconds: 900, user: { id: 1, fullName: 'Alex Buyer', email: 'alex@example.test', role: 'CUSTOMER', twoFactorEnabled: true, enabled: true, createdAt: '2026-12-10T00:00:00Z' } }));
    authApi.resend2fa.and.returnValue(of({ requires2fa: true, challengeId: 'challenge-1', maskedDestination: 'a***@example.test', expiresInSeconds: 300 }));
    authApi.isAdmin.and.returnValue(false);
    guestCartApi.mergeSnapshot.and.returnValue(null);
    cartApi.loadCart.and.returnValue(of({ id: 1, items: [], totalItems: 0, subtotal: 0, estimatedGst: 0, deliveryFee: 0, grandTotal: 0 } as CartDto));
    wishlistApi.loadWishlist.and.returnValue(of([]));
    await TestBed.configureTestingModule({
      imports: [AuthComponent],
      providers: [
        provideRouter([]),
        { provide: ActivatedRoute, useValue: { queryParamMap: of(convertToParamMap({})) } },
        { provide: AuthService, useValue: authApi },
        { provide: CartService, useValue: cartApi },
        { provide: GuestCartService, useValue: guestCartApi },
        { provide: WishlistService, useValue: wishlistApi },
        { provide: PaymentService, useValue: { getConfiguration: () => of({ razorpayEnabled: false }) } },
        { provide: ToastService, useValue: toast }
      ]
    }).compileComponents();
  });

  afterEach(() => TestBed.resetTestingModule());

  it('keeps the sign-in and registration tabs keyboard-operable', async () => {
    const fixture = TestBed.createComponent(AuthComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const loginTab = root.querySelector('#login-tab') as HTMLButtonElement;
    loginTab.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowRight', bubbles: true }));
    fixture.detectChanges();
    await fixture.whenStable();

    expect(root.querySelector('#signup-tab')?.getAttribute('aria-selected')).toBe('true');
    expect(document.activeElement?.id).toBe('signup-tab');
    expect(root.querySelector('#signup-panel')?.getAttribute('role')).toBe('tabpanel');
  });

  it('opens the 2FA dialog with focus, traps keyboard navigation, and returns focus on Escape', async () => {
    const fixture = TestBed.createComponent(AuthComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    const submit = root.querySelector('.full-btn') as HTMLButtonElement;
    submit.focus();
    (fixture.componentInstance as unknown as { loginEmail: string; loginPassword: string; submitLogin: () => void }).loginEmail = 'alex@example.test';
    (fixture.componentInstance as unknown as { loginEmail: string; loginPassword: string; submitLogin: () => void }).loginPassword = 'ValidPassword123!';
    (fixture.componentInstance as unknown as { submitLogin: () => void }).submitLogin();
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const dialog = root.querySelector('[data-otp-dialog]') as HTMLElement;
    expect(dialog.getAttribute('aria-modal')).toBe('true');
    expect(dialog.getAttribute('aria-describedby')).toBe('otp-modal-description');
    expect(document.activeElement?.id).toBe('twofa-otp');
    const closeButton = dialog.querySelector('.close-btn') as HTMLButtonElement;
    const resendButton = Array.from(dialog.querySelectorAll('button')).find((button) => button.textContent?.includes('Resend OTP')) as HTMLButtonElement;
    resendButton.focus();
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Tab' }));
    expect(document.activeElement).toBe(closeButton);
    closeButton.focus();
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Tab', shiftKey: true }));
    expect(document.activeElement).toBe(resendButton);
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();
    await fixture.whenStable();

    expect(root.querySelector('[data-otp-dialog]')).toBeNull();
    expect(document.activeElement).toBe(submit);
  });

  it('supports switching to forgot-password and submitting a reset token request', async () => {
    authApi.forgotPassword.and.returnValue(of(undefined));
    const fixture = TestBed.createComponent(AuthComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    const forgotBtn = Array.from(root.querySelectorAll('button')).find((b) =>
      b.textContent?.includes('Forgot password?')
    ) as HTMLButtonElement;
    forgotBtn.click();
    fixture.detectChanges();

    expect(root.querySelector('#forgot-panel')).not.toBeNull();
    const instance = fixture.componentInstance as unknown as {
      forgotEmail: string;
      submitForgotPassword: () => void;
    };
    instance.forgotEmail = 'alex@example.test';
    instance.submitForgotPassword();
    fixture.detectChanges();

    expect(authApi.forgotPassword).toHaveBeenCalledWith({ email: 'alex@example.test' });
    expect(root.querySelector('.alert-success')?.textContent).toContain('password reset instructions');
  });

  it('validates reset-password inputs and returns to login on success', async () => {
    authApi.resetPassword.and.returnValue(of(undefined));
    const fixture = TestBed.createComponent(AuthComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    const instance = fixture.componentInstance as unknown as {
      switchMode: (mode: 'login' | 'signup' | 'forgot' | 'reset') => void;
      resetToken: string;
      resetNewPassword: string;
      resetConfirmPassword: string;
      submitResetPassword: () => void;
    };
    instance.switchMode('reset');
    fixture.detectChanges();

    expect(root.querySelector('#reset-panel')).not.toBeNull();
    instance.resetToken = 'valid-reset-token-123456';
    instance.resetNewPassword = 'NewPassword@123';
    instance.resetConfirmPassword = 'NewPassword@123';
    instance.submitResetPassword();
    fixture.detectChanges();

    expect(authApi.resetPassword).toHaveBeenCalledWith({
      token: 'valid-reset-token-123456',
      newPassword: 'NewPassword@123'
    });
    expect(toast.showSuccess).toHaveBeenCalled();
    expect(root.querySelector('#login-panel')).not.toBeNull();
  });
});
