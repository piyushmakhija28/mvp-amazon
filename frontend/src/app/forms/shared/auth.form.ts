import type { UserRole } from '../../dto/shared/auth.dto';

/**
 * Inbound form payload for customer registration.
 */
export interface SignUpForm {
  readonly fullName: string;
  readonly email: string;
  readonly password: string;
  readonly dpdpConsent: true;
  readonly phone?: string;
}

/**
 * Inbound form payload for email/password authentication.
 */
export interface LoginForm {
  readonly email: string;
  readonly password: string;
}

/**
 * Inbound form payload for verifying a 6-digit 2FA OTP challenge.
 */
export interface VerifyOtpForm {
  readonly challengeId: string;
  readonly otpCode: string;
}

/**
 * Inbound form payload for requesting a fresh 2FA OTP.
 */
export interface ResendOtpForm {
  readonly challengeId: string;
}

/**
 * Inbound form payload for refreshing or revoking a refresh token.
 */
export interface RefreshTokenForm {
  readonly refreshToken: string;
}

/**
 * Inbound form payload for admin updates to a user's role or active status.
 */
export interface UserRoleUpdateForm {
  readonly role?: UserRole;
  readonly enabled?: boolean;
}

/** Inbound profile edit request; currentPassword is required when disabling 2FA. */
export interface UserProfileUpdateForm {
  readonly fullName?: string;
  readonly phone?: string;
  readonly twoFactorEnabled?: boolean;
  readonly currentPassword?: string;
}
