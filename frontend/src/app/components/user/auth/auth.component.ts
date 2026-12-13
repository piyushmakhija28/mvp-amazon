import { ChangeDetectionStrategy, Component, ElementRef, HostListener, OnInit, ViewChild, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { IconComponent } from '../../shared/icon/icon.component';
import { ActivatedRoute, Router } from '@angular/router';
import type { AuthChallengeDto } from '../../../dto/shared';
import type { LoginForm, SignUpForm } from '../../../forms/shared/auth.form';
import { ToastService } from '../../../services/shared/toast.service';
import { AuthService } from '../../../services/user/auth.service';
import { CartService } from '../../../services/user/cart.service';
import { GuestCartService } from '../../../services/user/guest-cart.service';
import { WishlistService } from '../../../services/user/wishlist.service';
import { DemoModeService } from '../../../services/shared/demo-mode.service';
import { PaymentService } from '../../../services/user/payment.service';

/**
 * Authentication view supporting customer sign-in, registration, demo account fill, and 2FA OTP verification.
 */
@Component({
  selector: 'app-auth',
  standalone: true,
  imports: [FormsModule, IconComponent],
  templateUrl: './auth.component.html',
  styleUrl: './auth.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AuthComponent implements OnInit {
  private readonly authService = inject(AuthService);
  private readonly cartService = inject(CartService);
  private readonly guestCartService = inject(GuestCartService);
  private readonly wishlistService = inject(WishlistService);
  private readonly toastService = inject(ToastService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly demoMode = inject(DemoModeService);
  private readonly paymentService = inject(PaymentService);

  protected readonly mode = signal<'login' | 'signup' | 'forgot' | 'reset'>('login');
  protected readonly loading = signal<boolean>(false);
  protected readonly challenge = signal<AuthChallengeDto | null>(null);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly forgotSuccessMessage = signal<string | null>(null);
  protected readonly resendLoading = signal<boolean>(false);
  protected readonly showDemoAccounts = signal(false);
  protected readonly showPassword = signal(false);

  protected loginEmail = '';
  protected loginPassword = '';

  protected signUpName = '';
  protected signUpEmail = '';
  protected signUpPhone = '';
  protected signUpPassword = '';
  protected acceptPrivacyPolicy = false;

  protected forgotEmail = '';
  protected resetToken = '';
  protected resetNewPassword = '';
  protected resetConfirmPassword = '';

  protected otpCode = '';
  private returnUrl = '/';
  private otpReturnFocus: HTMLElement | null = null;

  @ViewChild('otpDialog')
  set otpDialog(element: ElementRef<HTMLElement> | undefined) {
    if (element) {
      queueMicrotask(() => element.nativeElement.querySelector<HTMLInputElement>('#twofa-otp')?.focus());
    }
  }

  /**
   * Captures any redirect return URL and switches to sign-up mode when requested by the route.
   */
  ngOnInit(): void {
    this.paymentService.getConfiguration().subscribe({
      next: (configuration) => this.showDemoAccounts.set(this.demoMode.isEnabled(configuration)),
      error: () => this.showDemoAccounts.set(false)
    });
    this.route.queryParamMap.subscribe((params) => {
      this.returnUrl = params.get('returnUrl') || '/';
      const requestedMode = params.get('mode');
      if (requestedMode === 'signup') {
        this.mode.set('signup');
      } else if (requestedMode === 'forgot') {
        this.mode.set('forgot');
      } else if (requestedMode === 'reset') {
        this.mode.set('reset');
        const tokenParam = params.get('token');
        if (tokenParam) {
          this.resetToken = tokenParam;
        }
      }
    });
  }

  /**
   * Populates the login form with pre-seeded demo buyer or administrator credentials.
   *
   * @param role - Demo account role to populate
   */
  protected fillDemoCredentials(role: 'buyer' | 'admin'): void {
    this.mode.set('login');
    this.errorMessage.set(null);
    if (role === 'admin') {
      this.loginEmail = 'admin@amazonmvp.com';
      this.loginPassword = 'Admin@123';
    } else {
      this.loginEmail = 'buyer@amazonmvp.com';
      this.loginPassword = 'Buyer@123';
    }
  }

  protected onTabKeydown(event: KeyboardEvent, current: 'login' | 'signup'): void {
    if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) return;
    event.preventDefault();
    const next = event.key === 'Home' ? 'login'
      : event.key === 'End' ? 'signup'
        : current === 'login' ? 'signup' : 'login';
    this.mode.set(next);
    this.errorMessage.set(null);
    const id = next === 'login' ? 'login-tab' : 'signup-tab';
    queueMicrotask(() => document.getElementById(id)?.focus());
  }

  /**
   * Submits email and password credentials and opens the 2FA OTP modal when challenged.
   */
  protected submitLogin(): void {
    this.errorMessage.set(null);
    const email = this.loginEmail.trim();
    if (!email || !this.loginPassword) {
      this.errorMessage.set('Please enter both email and password.');
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      this.errorMessage.set('Enter a valid email address.');
      return;
    }

    const form: LoginForm = {
      email,
      password: this.loginPassword
    };

    this.loading.set(true);
    this.authService.login(form).subscribe({
      next: (res) => {
        this.loading.set(false);
        if (res.requires2fa) {
          this.otpReturnFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null;
          this.challenge.set(res);
          this.otpCode = '';
        } else {
          this.completeSignIn();
        }
      },
      error: (err: Error) => {
        this.loading.set(false);
        this.errorMessage.set(err.message);
      }
    });
  }

  /**
   * Registers a new customer account and switches to the login tab.
   */
  protected submitSignUp(): void {
    this.errorMessage.set(null);
    const name = this.signUpName.trim();
    const email = this.signUpEmail.trim();
    const phone = this.signUpPhone.trim();
    const passwordBytes = new TextEncoder().encode(this.signUpPassword).length;
    if (name.length < 2 || name.length > 100) {
      this.errorMessage.set('Enter a name between 2 and 100 characters.');
      return;
    }
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      this.errorMessage.set('Enter a valid email address.');
      return;
    }
    if (passwordBytes < 8 || passwordBytes > 72) {
      this.errorMessage.set('Choose a password that is 8 to 72 UTF-8 bytes long.');
      return;
    }
    if (phone && !/^\+?[0-9]{7,15}$/.test(phone)) {
      this.errorMessage.set('Enter a phone number with 7–15 digits and an optional leading +.');
      return;
    }
    if (!this.acceptPrivacyPolicy) {
      this.errorMessage.set('Accept the privacy notice and data processing terms to create your account.');
      return;
    }

    const form: SignUpForm = {
      fullName: name,
      email,
      password: this.signUpPassword,
      dpdpConsent: true,
      phone: phone || undefined
    };

    this.loading.set(true);
    this.authService.signUp(form).subscribe({
      next: () => {
        this.loading.set(false);
        this.toastService.showSuccess('Account created! Please sign in.');
        this.loginEmail = form.email;
        this.loginPassword = '';
        this.mode.set('login');
      },
      error: (err: Error) => {
        this.loading.set(false);
        this.errorMessage.set(err.message);
      }
    });
  }

  /**
   * Applies the visible development OTP hint directly into the 2FA verification input.
   */
  protected fillDemoOtp(): void {
    const hint = this.challenge()?.devOtpHint;
    if (hint) {
      this.otpCode = hint;
    }
  }

  /**
   * Verifies the 6-digit 2FA OTP code against the active challenge.
   */
  protected submitOtp(): void {
    const activeChallenge = this.challenge();
    if (!activeChallenge?.challengeId) {
      return;
    }
    if (!/^[0-9]{6}$/.test(this.otpCode.trim())) {
      this.errorMessage.set('Enter a valid 6-digit OTP code.');
      return;
    }

    this.loading.set(true);
    this.authService
      .verify2fa({ challengeId: activeChallenge.challengeId, otpCode: this.otpCode.trim() })
      .subscribe({
        next: () => {
          this.loading.set(false);
          this.challenge.set(null);
          this.completeSignIn();
        },
        error: (err: Error) => {
          this.loading.set(false);
          this.errorMessage.set(err.message);
        }
      });
  }

  /**
   * Requests a fresh simulated 2FA OTP for the active challenge.
   */
  protected resendOtp(): void {
    const activeChallenge = this.challenge();
    if (!activeChallenge?.challengeId) {
      return;
    }

    this.resendLoading.set(true);
    this.authService.resend2fa({ challengeId: activeChallenge.challengeId }).subscribe({
      next: (updated) => {
        this.resendLoading.set(false);
        this.challenge.set(updated);
        this.otpCode = '';
        this.toastService.showInfo('A new verification code has been sent.');
      },
      error: (err: Error) => {
        this.resendLoading.set(false);
        this.errorMessage.set(err.message);
      }
    });
  }

  /**
   * Switches between authentication views and clears transient form feedback.
   *
   * @param nextMode - Target authentication view mode
   */
  protected switchMode(nextMode: 'login' | 'signup' | 'forgot' | 'reset'): void {
    this.mode.set(nextMode);
    this.errorMessage.set(null);
    this.forgotSuccessMessage.set(null);
  }

  /**
   * Submits a non-enumerating password reset token request for the entered email.
   */
  protected submitForgotPassword(): void {
    this.errorMessage.set(null);
    this.forgotSuccessMessage.set(null);
    const email = this.forgotEmail.trim();
    if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
      this.errorMessage.set('Enter a valid email address.');
      return;
    }

    this.loading.set(true);
    this.authService.forgotPassword({ email }).subscribe({
      next: () => {
        this.loading.set(false);
        this.forgotSuccessMessage.set(
          'If an active account exists for that email, password reset instructions have been sent.'
        );
      },
      error: (err: Error) => {
        this.loading.set(false);
        this.errorMessage.set(err.message);
      }
    });
  }

  /**
   * Submits a single-use reset token and new password to complete account recovery.
   */
  protected submitResetPassword(): void {
    this.errorMessage.set(null);
    const token = this.resetToken.trim();
    if (token.length < 16) {
      this.errorMessage.set('Enter a valid password reset token.');
      return;
    }
    if (this.resetNewPassword.length < 8) {
      this.errorMessage.set('New password must be at least 8 characters long.');
      return;
    }
    if (this.resetNewPassword !== this.resetConfirmPassword) {
      this.errorMessage.set('New password and confirmation do not match.');
      return;
    }

    this.loading.set(true);
    this.authService.resetPassword({ token, newPassword: this.resetNewPassword }).subscribe({
      next: () => {
        this.loading.set(false);
        this.resetToken = '';
        this.resetNewPassword = '';
        this.resetConfirmPassword = '';
        this.toastService.showSuccess('Password reset successfully. Sign in with your new password.');
        this.switchMode('login');
      },
      error: (err: Error) => {
        this.loading.set(false);
        this.errorMessage.set(err.message);
      }
    });
  }

  /**
   * Closes the active 2FA challenge modal.
   */
  protected cancelChallenge(): void {
    if (this.loading() || this.resendLoading()) return;
    this.challenge.set(null);
    this.otpCode = '';
    this.errorMessage.set(null);
    queueMicrotask(() => this.otpReturnFocus?.focus());
  }

  @HostListener('document:keydown', ['$event'])
  protected handleOtpKeydown(event: KeyboardEvent): void {
    const dialog = document.querySelector<HTMLElement>('[data-otp-dialog]');
    if (!dialog) return;
    if (event.key === 'Escape') {
      event.preventDefault();
      this.cancelChallenge();
      return;
    }
    if (event.key !== 'Tab') return;
    const focusable = [...dialog.querySelectorAll<HTMLElement>(
      'button:not([disabled]), input:not([disabled]), [href], [tabindex]:not([tabindex="-1"])'
    )].filter((element) => element.offsetParent !== null);
    if (!focusable.length) return;
    const first = focusable[0];
    const last = focusable[focusable.length - 1];
    if (event.shiftKey && document.activeElement === first) {
      event.preventDefault();
      last.focus();
    } else if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault();
      first.focus();
    }
  }

  private completeSignIn(): void {
    if (this.authService.isAdmin()) {
      this.finishSignIn();
      return;
    }
    this.wishlistService.loadWishlist().subscribe({ error: () => undefined });
    const guestCart = this.guestCartService.mergeSnapshot();
    if (!guestCart) {
      this.finishSignIn();
      return;
    }
    this.cartService.mergeGuestCart(guestCart).subscribe({
      next: () => {
        this.guestCartService.clear();
        this.finishSignIn();
      },
      error: (err: Error) => {
        // Retain the same merge key and payload so a later sign-in retry cannot duplicate a committed merge.
        this.toastService.showError(`Signed in, but the bag could not sync yet: ${err.message}`);
        this.finishSignIn();
      }
    });
  }

  private finishSignIn(): void {
    const isAdmin = this.authService.isAdmin();
    if (!isAdmin) {
      this.cartService.loadCart().subscribe({ error: () => undefined });
    }
    this.toastService.showSuccess('Signed in successfully.');
    const safeLocalPath = this.returnUrl.startsWith('/') && !this.returnUrl.startsWith('//')
      && !this.returnUrl.startsWith('/auth/login');
    const destination = isAdmin
      ? (safeLocalPath && this.returnUrl.startsWith('/admin') ? this.returnUrl : '/admin')
      : (safeLocalPath && !this.returnUrl.startsWith('/admin') ? this.returnUrl : '/');
    void this.router.navigateByUrl(destination);
  }
}
