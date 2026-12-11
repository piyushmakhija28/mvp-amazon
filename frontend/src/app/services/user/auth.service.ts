import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import type { AuthChallengeDto, AuthTokenDto, UserDto } from '../../dto/shared';
import type {
  ChangePasswordForm,
  ForgotPasswordForm,
  LoginForm,
  RefreshTokenForm,
  ResendOtpForm,
  ResetPasswordForm,
  SignUpForm,
  UserProfileUpdateForm,
  VerifyOtpForm
} from '../../forms/shared/auth.form';
import { ApiClientService } from '../shared/api-client.service';

const ACCESS_TOKEN_KEY = 'amazon_mvp_access_token';
const REFRESH_TOKEN_KEY = 'amazon_mvp_refresh_token';
const USER_STORAGE_KEY = 'amazon_mvp_user';

/**
 * Manages authentication state, JWT persistence, and 2FA OTP verification using Angular Signals.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly api = inject(ApiClientService);
  private readonly router = inject(Router);

  private readonly _currentUser = signal<UserDto | null>(this.readStoredUser());
  private readonly _accessToken = signal<string | null>(this.readStorage(ACCESS_TOKEN_KEY));

  /**
   * Read-only signal of the currently authenticated user profile, or null when signed out.
   */
  readonly currentUser = this._currentUser.asReadonly();

  /**
   * Computed signal indicating whether a valid access token and user session exist.
   */
  readonly isAuthenticated = computed(() => this._accessToken() !== null && this._currentUser() !== null);

  /**
   * Computed signal indicating whether the authenticated user holds the ADMIN role.
   */
  readonly isAdmin = computed(() => this._currentUser()?.role === 'ADMIN');

  /**
   * Returns the current JWT access token from memory or local storage.
   *
   * @returns The bearer token string, or null if unauthenticated
   */
  getAccessToken(): string | null {
    return this._accessToken();
  }

  /**
   * Registers a new customer account.
   *
   * @param form - Customer registration payload
   * @returns Observable emitting the created user profile
   */
  signUp(form: SignUpForm): Observable<UserDto> {
    return this.api.post<UserDto, SignUpForm>('/auth/signup', form);
  }

  /**
   * Submits login credentials and receives either a 2FA challenge or immediate JWT tokens.
   *
   * @param form - Email and password credentials
   * @returns Observable emitting the authentication challenge or token bundle
   */
  login(form: LoginForm): Observable<AuthChallengeDto> {
    return this.api.post<AuthChallengeDto, LoginForm>('/auth/login', form).pipe(
      tap((challenge) => {
        if (!challenge.requires2fa && challenge.tokens) {
          this.persistSession(challenge.tokens);
        }
      })
    );
  }

  /**
   * Verifies the 6-digit 2FA OTP code and persists the issued JWT session.
   *
   * @param form - Challenge ID and 6-digit OTP code
   * @returns Observable emitting the issued JWT tokens and user profile
   */
  verify2fa(form: VerifyOtpForm): Observable<AuthTokenDto> {
    return this.api.post<AuthTokenDto, VerifyOtpForm>('/auth/verify-2fa', form).pipe(
      tap((tokens) => this.persistSession(tokens))
    );
  }

  /**
   * Requests a fresh simulated 2FA OTP for an active challenge.
   *
   * @param form - Active challenge identifier
   * @returns Observable emitting the refreshed challenge details
   */
  resend2fa(form: ResendOtpForm): Observable<AuthChallengeDto> {
    return this.api.post<AuthChallengeDto, ResendOtpForm>('/auth/resend-2fa', form);
  }

  /**
   * Exchanges the stored refresh token for a new token pair.
   *
   * @returns Observable emitting the refreshed JWT tokens
   */
  refreshToken(): Observable<AuthTokenDto> {
    const refreshToken = this.readStorage(REFRESH_TOKEN_KEY) ?? '';
    return this.api
      .post<AuthTokenDto, RefreshTokenForm>('/auth/refresh', { refreshToken })
      .pipe(tap((tokens) => this.persistSession(tokens)));
  }

  /**
   * Fetches the latest profile for the currently authenticated user.
   *
   * @returns Observable emitting the current user profile
   */
  loadCurrentUser(): Observable<UserDto> {
    return this.api.get<UserDto>('/auth/me').pipe(
      tap((user) => {
        this._currentUser.set(user);
        this.writeStorage(USER_STORAGE_KEY, JSON.stringify(user));
      })
    );
  }

  /** Loads or saves the authenticated user's editable profile through the dedicated Users API. */
  updateCurrentUserProfile(form: UserProfileUpdateForm): Observable<UserDto> {
    return this.api.put<UserDto, UserProfileUpdateForm>('/users/me', form).pipe(
      tap((user) => {
        this._currentUser.set(user);
        this.writeStorage(USER_STORAGE_KEY, JSON.stringify(user));
      })
    );
  }

  /**
   * Requests a password reset token for the supplied email address.
   *
   * @param form - Forgot password request containing email
   * @returns Observable completing when the request is accepted
   */
  forgotPassword(form: ForgotPasswordForm): Observable<void> {
    return this.api.post<void, ForgotPasswordForm>('/auth/forgot-password', form);
  }

  /**
   * Resets a user's password using a single-use opaque reset token.
   *
   * @param form - Reset token and new password
   * @returns Observable completing when the password has been reset
   */
  resetPassword(form: ResetPasswordForm): Observable<void> {
    return this.api.post<void, ResetPasswordForm>('/auth/reset-password', form);
  }

  /**
   * Changes the authenticated user's password after verifying their current password.
   *
   * @param form - Current and new password payload
   * @returns Observable completing when the password has been updated
   */
  changePassword(form: ChangePasswordForm): Observable<void> {
    return this.api.post<void, ChangePasswordForm>('/users/me/change-password', form);
  }

  /**
   * Revokes the refresh token on the server and clears local session state.
   */
  logout(): void {
    const refreshToken = this.readStorage(REFRESH_TOKEN_KEY);
    if (refreshToken) {
      this.api.post<void, RefreshTokenForm>('/auth/logout', { refreshToken }).subscribe({
        error: () => undefined
      });
    }
    this.clearSession();
    void this.router.navigate(['/']);
  }

  /**
   * Clears all persisted authentication tokens and user state without calling the server.
   */
  clearSession(): void {
    this._accessToken.set(null);
    this._currentUser.set(null);
    localStorage.removeItem(ACCESS_TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
    localStorage.removeItem(USER_STORAGE_KEY);
  }

  private persistSession(tokens: AuthTokenDto): void {
    this._accessToken.set(tokens.accessToken);
    this._currentUser.set(tokens.user);
    this.writeStorage(ACCESS_TOKEN_KEY, tokens.accessToken);
    this.writeStorage(REFRESH_TOKEN_KEY, tokens.refreshToken);
    this.writeStorage(USER_STORAGE_KEY, JSON.stringify(tokens.user));
  }

  private readStorage(key: string): string | null {
    try {
      return localStorage.getItem(key);
    } catch {
      return null;
    }
  }

  private writeStorage(key: string, value: string): void {
    try {
      localStorage.setItem(key, value);
    } catch {
      return;
    }
  }

  private readStoredUser(): UserDto | null {
    const raw = this.readStorage(USER_STORAGE_KEY);
    if (!raw) {
      return null;
    }
    try {
      return JSON.parse(raw) as UserDto;
    } catch {
      return null;
    }
  }
}
