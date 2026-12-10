/**
 * Supported user authorization roles.
 */
export type UserRole = 'CUSTOMER' | 'ADMIN';

/**
 * Full authenticated user profile DTO.
 */
export interface UserDto {
  readonly id: number;
  readonly fullName: string;
  readonly email: string;
  readonly phone?: string;
  readonly role: UserRole;
  readonly twoFactorEnabled: boolean;
  readonly enabled: boolean;
  readonly dpdpConsentAt?: string;
  readonly createdAt: string;
}

/**
 * Compact user summary DTO for admin user management lists.
 */
export interface UserSummaryDto {
  readonly id: number;
  readonly fullName: string;
  readonly email: string;
  readonly role: UserRole;
  readonly enabled: boolean;
}

/**
 * Outbound JWT access/refresh token pair with authenticated user profile.
 */
export interface AuthTokenDto {
  readonly accessToken: string;
  readonly refreshToken: string;
  readonly tokenType: string;
  readonly expiresInSeconds: number;
  readonly user: UserDto;
}

/**
 * Outbound authentication challenge returned when 2FA is required or bypassed.
 */
export interface AuthChallengeDto {
  readonly requires2fa: boolean;
  readonly challengeId?: string;
  readonly maskedDestination?: string;
  readonly expiresInSeconds?: number;
  readonly devOtpHint?: string;
  readonly tokens?: AuthTokenDto;
}
