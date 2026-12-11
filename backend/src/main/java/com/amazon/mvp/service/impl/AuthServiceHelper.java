package com.amazon.mvp.service.impl;

import com.amazon.mvp.dto.AuthChallengeDto;
import com.amazon.mvp.dto.AuthTokenDto;
import com.amazon.mvp.dto.UserDto;
import com.amazon.mvp.entity.RefreshToken;
import com.amazon.mvp.entity.TwoFactorChallenge;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.repository.PasswordResetTokenRepository;
import com.amazon.mvp.repository.RefreshTokenRepository;
import com.amazon.mvp.repository.TwoFactorChallengeRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.JwtService;
import com.amazon.mvp.security.TokenHash;
import com.amazon.mvp.service.OtpDeliveryService;
import com.amazon.mvp.service.PasswordResetDeliveryService;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Abstract helper providing shared token issuance, 2FA challenge creation, and DTO mapping for AuthServicesImpl.
 */
abstract class AuthServiceHelper {

    protected static final int OTP_EXPIRY_SECONDS = 300;
    protected static final int PASSWORD_RESET_EXPIRY_SECONDS = 900;
    protected static final SecureRandom SECURE_RANDOM = new SecureRandom();

    protected final UserRepository userRepository;
    protected final TwoFactorChallengeRepository challengeRepository;
    protected final RefreshTokenRepository refreshTokenRepository;
    protected final PasswordResetTokenRepository passwordResetTokenRepository;
    protected final PasswordEncoder passwordEncoder;
    protected final JwtService jwtService;
    protected final long refreshExpirationSeconds;
    protected final boolean exposeDevOtp;
    protected final OtpDeliveryService otpDeliveryService;
    protected final PasswordResetDeliveryService passwordResetDeliveryService;

    /**
     * Constructs AuthServiceHelper with required repositories, encoder, delivery services, and JWT configuration.
     *
     * @param userRepository               user repository
     * @param challengeRepository          2FA challenge repository
     * @param refreshTokenRepository       refresh token repository
     * @param passwordResetTokenRepository password reset token repository
     * @param passwordEncoder              password encoder
     * @param jwtService                   JWT token service
     * @param refreshExpirationSeconds     refresh token lifetime in seconds
     * @param exposeDevOtp                 whether to include devOtpHint in challenge responses
     * @param otpDeliveryService           2FA OTP delivery service
     * @param passwordResetDeliveryService password reset token delivery service
     */
    protected AuthServiceHelper(
            UserRepository userRepository,
            TwoFactorChallengeRepository challengeRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            long refreshExpirationSeconds,
            boolean exposeDevOtp,
            OtpDeliveryService otpDeliveryService,
            PasswordResetDeliveryService passwordResetDeliveryService) {
        this.userRepository = userRepository;
        this.challengeRepository = challengeRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshExpirationSeconds = refreshExpirationSeconds;
        this.exposeDevOtp = exposeDevOtp;
        this.otpDeliveryService = otpDeliveryService;
        this.passwordResetDeliveryService = passwordResetDeliveryService;
    }

    /**
     * Maps a domain User entity to an outbound UserDto.
     *
     * @param user domain User
     * @return mapped UserDto
     */
    protected UserDto toUserDto(User user) {
        return UserDto.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .role(user.getRole())
                .twoFactorEnabled(user.isTwoFactorEnabled())
                .enabled(user.isEnabled())
                .dpdpConsentAt(user.getDpdpConsentAt())
                .createdAt(user.getCreatedAt())
                .build();
    }

    /**
     * Issues a new access JWT and persisted refresh token pair for the authenticated user.
     *
     * @param user authenticated user
     * @return populated AuthTokenDto
     */
    protected AuthTokenDto issueTokens(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String refreshValue = UUID.randomUUID() + "-" + UUID.randomUUID();
        RefreshToken refreshToken = RefreshToken.builder()
                .tokenHash(TokenHash.sha256(refreshValue))
                .user(user)
                .expiresAt(LocalDateTime.now().plusSeconds(refreshExpirationSeconds))
                .revoked(false)
                .build();
        refreshTokenRepository.save(refreshToken);

        return AuthTokenDto.builder()
                .accessToken(accessToken)
                .refreshToken(refreshValue)
                .tokenType("Bearer")
                .expiresInSeconds(jwtService.getAccessExpirationSeconds())
                .user(toUserDto(user))
                .build();
    }

    /**
     * Creates and persists a new 6-digit 2FA OTP challenge for the given user.
     *
     * @param user target user
     * @return persisted TwoFactorChallenge
     */
    protected TwoFactorChallenge createChallenge(User user) {
        String otp = generateOtpCode();
        TwoFactorChallenge challenge = TwoFactorChallenge.builder()
                .id(UUID.randomUUID().toString())
                .user(user)
                .otpHash(passwordEncoder.encode(otp))
                .rawOtpCode(otp)
                .expiresAt(LocalDateTime.now().plusSeconds(OTP_EXPIRY_SECONDS))
                .consumed(false)
                .build();
        TwoFactorChallenge saved = challengeRepository.save(challenge);
        saved.setRawOtpCode(otp);
        return saved;
    }

    /**
     * Builds an AuthChallengeDto with masked destination and optional development OTP hint.
     *
     * @param challenge 2FA challenge entity
     * @param user      target user
     * @return populated AuthChallengeDto
     */
    protected AuthChallengeDto buildChallengeDto(TwoFactorChallenge challenge, User user) {
        return AuthChallengeDto.builder()
                .requires2fa(true)
                .challengeId(challenge.getId())
                .maskedDestination(maskEmail(user.getEmail()))
                .expiresInSeconds(OTP_EXPIRY_SECONDS)
                .devOtpHint(exposeDevOtp ? challenge.getRawOtpCode() : null)
                .build();
    }

    /**
     * Generates a cryptographically random 6-digit numeric OTP string.
     *
     * @return 6-digit OTP code
     */
    protected String generateOtpCode() {
        return String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
    }

    /**
     * Generates a cryptographically random 32-byte URL-safe opaque token for password reset.
     *
     * @return URL-safe opaque token string
     */
    protected String generatePasswordResetToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Masks a user's email address for display in 2FA challenge responses.
     *
     * @param email raw email address
     * @return masked email string
     */
    protected String maskEmail(String email) {
        int atIndex = email.indexOf('@');
        if (atIndex <= 1) {
            return "***" + (atIndex >= 0 ? email.substring(atIndex) : "");
        }
        return email.charAt(0) + "***" + email.substring(atIndex - 1);
    }
}
