package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.AuthChallengeDto;
import com.amazon.mvp.dto.AuthTokenDto;
import com.amazon.mvp.dto.UserDto;
import com.amazon.mvp.entity.PasswordResetToken;
import com.amazon.mvp.entity.RefreshToken;
import com.amazon.mvp.entity.TwoFactorChallenge;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ForbiddenException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.exception.UnauthorizedException;
import com.amazon.mvp.form.ChangePasswordForm;
import com.amazon.mvp.form.ForgotPasswordForm;
import com.amazon.mvp.form.LoginForm;
import com.amazon.mvp.form.RefreshTokenForm;
import com.amazon.mvp.form.ResendOtpForm;
import com.amazon.mvp.form.ResetPasswordForm;
import com.amazon.mvp.form.SignUpForm;
import com.amazon.mvp.form.UserProfileUpdateForm;
import com.amazon.mvp.form.VerifyOtpForm;
import com.amazon.mvp.repository.PasswordResetTokenRepository;
import com.amazon.mvp.repository.RefreshTokenRepository;
import com.amazon.mvp.repository.TwoFactorChallengeRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.CustomUserDetails;
import com.amazon.mvp.security.JwtService;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.security.TokenHash;
import com.amazon.mvp.service.AuthServices;
import com.amazon.mvp.service.OtpDeliveryRequest;
import com.amazon.mvp.service.OtpDeliveryService;
import com.amazon.mvp.service.PasswordResetDeliveryService;
import com.amazon.mvp.enums.OtpDeliveryReferenceType;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service implementation handling registration, credential authentication, delivered 2FA OTP verification, and JWT lifecycle.
 */
@Slf4j
@Service
class AuthServicesImpl extends AuthServiceHelper implements AuthServices {

    private static final int MAX_OTP_ATTEMPTS = 3;
    private static final int MAX_OTP_RESENDS = 3;

    AuthServicesImpl(
            UserRepository userRepository,
            TwoFactorChallengeRepository challengeRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordResetTokenRepository passwordResetTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            @Value("${app.jwt.refresh-expiration-seconds:604800}") long refreshExpirationSeconds,
            @Value("${app.auth.expose-dev-otp:false}") boolean exposeDevOtp,
            OtpDeliveryService otpDeliveryService,
            PasswordResetDeliveryService passwordResetDeliveryService) {
        super(
                userRepository,
                challengeRepository,
                refreshTokenRepository,
                passwordResetTokenRepository,
                passwordEncoder,
                jwtService,
                refreshExpirationSeconds,
                exposeDevOtp,
                otpDeliveryService,
                passwordResetDeliveryService);
    }

    @Override
    @Transactional
    public ApiResponseDto<UserDto> signUp(SignUpForm form) {
        if (form.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadRequestException("Password must not exceed 72 UTF-8 bytes");
        }
        if (!Boolean.TRUE.equals(form.getDpdpConsent())) {
            throw new BadRequestException("DPDP privacy consent must be accepted to register");
        }
        String normalizedEmail = form.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BusinessConflictException("An account with this email already exists");
        }

        User user = User.builder()
                .fullName(form.getFullName().trim())
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(form.getPassword()))
                .phone(form.getPhone() != null ? form.getPhone().trim() : null)
                .role(Role.CUSTOMER)
                .twoFactorEnabled(true)
                .enabled(true)
                .dpdpConsentAt(LocalDateTime.now())
                .privacyPolicyVersion("1.0")
                .build();
        User saved = userRepository.save(user);
        log.info("Registered new userId={} role={}", saved.getId(), saved.getRole());
        return ApiResponseDto.ok(toUserDto(saved), ServiceMessageConstants.SIGNUP_SUCCESS, 201);
    }

    @Override
    @Transactional
    public ApiResponseDto<AuthChallengeDto> login(LoginForm form) {
        if (form.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new UnauthorizedException("Invalid email or password");
        }
        User user = userRepository.findByEmailIgnoreCase(form.getEmail().trim())
                .orElseThrow(() -> {
                    log.warn("Failed login attempt for unknown email");
                    return new UnauthorizedException("Invalid email or password");
                });

        if (!user.isEnabled()) {
            log.warn("Disabled user attempted login userId={}", user.getId());
            throw new UnauthorizedException("User account is disabled");
        }
        if (!passwordEncoder.matches(form.getPassword(), user.getPasswordHash())) {
            log.warn("Failed login password mismatch userId={}", user.getId());
            throw new UnauthorizedException("Invalid email or password");
        }

        if (!user.isTwoFactorEnabled()) {
            AuthTokenDto tokens = issueTokens(user);
            AuthChallengeDto direct = AuthChallengeDto.builder()
                    .requires2fa(false)
                    .tokens(tokens)
                    .build();
            log.info("Direct login succeeded userId={}", user.getId());
            return ApiResponseDto.ok(direct, ServiceMessageConstants.LOGIN_SUCCESS, 200);
        }

        TwoFactorChallenge challenge = createChallenge(user);
        otpDeliveryService.send(new OtpDeliveryRequest(
                user.getEmail(),
                "sign in",
                challenge.getRawOtpCode(),
                OTP_EXPIRY_SECONDS,
                OtpDeliveryReferenceType.TWO_FACTOR_CHALLENGE,
                challenge.getId(),
                challenge.getOtpHash()));
        log.info("2FA challenge created userId={} challengeId={}", user.getId(), challenge.getId());
        return ApiResponseDto.ok(
                buildChallengeDto(challenge, user),
                ServiceMessageConstants.LOGIN_CHALLENGE,
                200);
    }

    @Override
    @Transactional
    public ApiResponseDto<AuthTokenDto> verify2fa(VerifyOtpForm form) {
        TwoFactorChallenge challenge = challengeRepository.findByIdForUpdate(form.getChallengeId())
                .orElseThrow(() -> new UnauthorizedException("Invalid 2FA challenge"));
        User challengeUser = userRepository.findByIdForUpdate(challenge.getUser().getId())
                .orElseThrow(() -> new UnauthorizedException("Invalid 2FA challenge"));
        if (!challengeUser.isEnabled()) {
            throw new UnauthorizedException("User account is disabled");
        }

        if (challenge.isLocked()) {
            return ApiResponseDto.error("2FA challenge is locked after too many failed attempts. Please log in again.", 401);
        }
        if (challenge.isConsumed() || challenge.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new UnauthorizedException("2FA challenge has expired or was already used");
        }
        if (!passwordEncoder.matches(form.getOtpCode(), challenge.getOtpHash())) {
            int attempts = challenge.getAttemptCount() + 1;
            challenge.setAttemptCount(attempts);
            if (attempts >= MAX_OTP_ATTEMPTS) {
                challenge.setLocked(true);
                challenge.setConsumed(true);
                log.warn("2FA challenge locked after {} failed attempts challengeId={}", attempts, challenge.getId());
            } else {
                log.warn("Invalid 2FA OTP attempt {}/{} challengeId={}", attempts, MAX_OTP_ATTEMPTS, challenge.getId());
            }
            challengeRepository.save(challenge);
            return ApiResponseDto.error(attempts >= MAX_OTP_ATTEMPTS
                    ? "2FA challenge locked due to maximum failed attempts"
                    : "Invalid 2FA verification code", 401);
        }

        challenge.setConsumed(true);
        challengeRepository.save(challenge);
        AuthTokenDto tokens = issueTokens(challengeUser);
        log.info("2FA verified userId={}", challengeUser.getId());
        return ApiResponseDto.ok(tokens, ServiceMessageConstants.LOGIN_SUCCESS, 200);
    }

    @Override
    @Transactional
    public ApiResponseDto<AuthChallengeDto> resend2fa(ResendOtpForm form) {
        TwoFactorChallenge challenge = challengeRepository.findByIdForUpdate(form.getChallengeId())
                .orElseThrow(() -> new ResourceNotFoundException("2FA challenge not found"));
        User challengeUser = userRepository.findByIdForUpdate(challenge.getUser().getId())
                .orElseThrow(() -> new UnauthorizedException("Invalid 2FA challenge"));
        if (!challengeUser.isEnabled()) {
            throw new UnauthorizedException("User account is disabled");
        }

        if (challenge.isLocked() || challenge.isConsumed()) {
            throw new UnauthorizedException("2FA challenge has already been completed or locked");
        }
        if (challenge.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new UnauthorizedException("2FA challenge has expired");
        }
        if (challenge.getResendCount() >= MAX_OTP_RESENDS) {
            challenge.setLocked(true);
            challenge.setConsumed(true);
            challengeRepository.save(challenge);
            log.warn("2FA challenge locked due to max resends challengeId={}", challenge.getId());
            return ApiResponseDto.error("Maximum OTP resend limit exceeded. Please log in again.", 401);
        }

        challenge.setResendCount(challenge.getResendCount() + 1);
        String otp = generateOtpCode();
        challenge.setOtpHash(passwordEncoder.encode(otp));
        challenge.setRawOtpCode(otp);
        challenge.setExpiresAt(LocalDateTime.now().plusSeconds(OTP_EXPIRY_SECONDS));
        TwoFactorChallenge saved = challengeRepository.save(challenge);
        saved.setRawOtpCode(otp);
        otpDeliveryService.send(new OtpDeliveryRequest(
                challengeUser.getEmail(),
                "sign in",
                otp,
                OTP_EXPIRY_SECONDS,
                OtpDeliveryReferenceType.TWO_FACTOR_CHALLENGE,
                saved.getId(),
                saved.getOtpHash()));
        return ApiResponseDto.ok(
                buildChallengeDto(saved, challengeUser),
                ServiceMessageConstants.OTP_RESENT,
                200);
    }

    @Override
    @Transactional
    public ApiResponseDto<AuthTokenDto> refreshToken(RefreshTokenForm form) {
        RefreshToken existing = refreshTokenRepository.findByTokenHashForUpdate(TokenHash.sha256(form.getRefreshToken()))
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));

        if (existing.isRevoked()) {
            int revokedCount = refreshTokenRepository.revokeAllActiveByUserId(existing.getUser().getId());
            log.warn("Refresh token reuse detected for userId={}; revoked {} active tokens",
                    existing.getUser().getId(), revokedCount);
            return ApiResponseDto.error("Refresh token has already been revoked", 401);
        }
        if (existing.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new UnauthorizedException("Refresh token has expired or been revoked");
        }
        if (!existing.getUser().isEnabled()) {
            throw new UnauthorizedException("User account is disabled");
        }

        existing.setRevoked(true);
        refreshTokenRepository.save(existing);

        AuthTokenDto tokens = issueTokens(existing.getUser());
        return ApiResponseDto.ok(tokens, ServiceMessageConstants.TOKEN_REFRESHED, 200);
    }

    @Override
    @Transactional
    public ApiResponseDto<Void> logout(RefreshTokenForm form) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long currentUserId = (auth != null && auth.getPrincipal() instanceof CustomUserDetails details)
                ? details.getUser().getId()
                : null;

        refreshTokenRepository.findByTokenHash(TokenHash.sha256(form.getRefreshToken()))
                .ifPresent(token -> {
                    if (currentUserId != null && !token.getUser().getId().equals(currentUserId)) {
                        throw new ForbiddenException("Cannot revoke a refresh token belonging to another user");
                    }
                    token.setRevoked(true);
                    refreshTokenRepository.save(token);
                });
        return ApiResponseDto.ok(null, ServiceMessageConstants.LOGOUT_SUCCESS, 200);
    }

    @Override
    public ApiResponseDto<UserDto> getCurrentUser() {
        User current = SecurityUtils.getCurrentUser();
        User fresh = userRepository.findById(current.getId())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        return ApiResponseDto.ok(toUserDto(fresh), ServiceMessageConstants.PROFILE_FETCHED, 200);
    }

    @Override
    @Transactional
    public ApiResponseDto<UserDto> updateCurrentUserProfile(UserProfileUpdateForm form) {
        User current = SecurityUtils.getCurrentUser();
        User fresh = userRepository.findById(current.getId())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (fresh.isTwoFactorEnabled() && Boolean.FALSE.equals(form.getTwoFactorEnabled())) {
            if (form.getCurrentPassword() == null || form.getCurrentPassword().isBlank()
                    || !passwordEncoder.matches(form.getCurrentPassword(), fresh.getPasswordHash())) {
                throw new UnauthorizedException("Valid current password is required to disable two-factor authentication");
            }
        }
        if (form.getFullName() != null && !form.getFullName().isBlank()) {
            fresh.setFullName(form.getFullName().trim());
        }
        if (form.getPhone() != null) {
            fresh.setPhone(form.getPhone().trim());
        }
        if (form.getTwoFactorEnabled() != null) {
            fresh.setTwoFactorEnabled(form.getTwoFactorEnabled());
        }
        User saved = userRepository.save(fresh);
        log.info("Updated user profile userId={}", saved.getId());
        return ApiResponseDto.ok(toUserDto(saved), ServiceMessageConstants.PROFILE_UPDATED, 200);
    }

    @Override
    @Transactional
    public ApiResponseDto<Void> forgotPassword(ForgotPasswordForm form) {
        String normalizedEmail = form.getEmail().trim().toLowerCase(Locale.ROOT);
        userRepository.findByEmailIgnoreCase(normalizedEmail).ifPresent(user -> {
            if (!user.isEnabled()) {
                log.warn("Ignored password reset request for disabled userId={}", user.getId());
                return;
            }
            LocalDateTime now = LocalDateTime.now();
            passwordResetTokenRepository.invalidateActiveByUserId(user.getId(), now);
            String rawToken = generatePasswordResetToken();
            LocalDateTime expiresAt = now.plusSeconds(PASSWORD_RESET_EXPIRY_SECONDS);
            PasswordResetToken resetToken = PasswordResetToken.builder()
                    .user(user)
                    .tokenHash(TokenHash.sha256(rawToken))
                    .expiresAt(expiresAt)
                    .build();
            passwordResetTokenRepository.save(resetToken);
            passwordResetDeliveryService.sendPasswordResetToken(user.getEmail(), rawToken, expiresAt);
            log.info("Issued password reset token for userId={}", user.getId());
        });
        return ApiResponseDto.ok(null, ServiceMessageConstants.PASSWORD_RESET_REQUESTED, 200);
    }

    @Override
    @Transactional
    public ApiResponseDto<Void> resetPassword(ResetPasswordForm form) {
        if (form.getNewPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadRequestException("Password must not exceed 72 UTF-8 bytes");
        }
        LocalDateTime now = LocalDateTime.now();
        PasswordResetToken resetToken = passwordResetTokenRepository
                .findByTokenHashForUpdate(TokenHash.sha256(form.getToken().trim()))
                .orElseThrow(() -> new BadRequestException("Invalid or expired password reset token"));

        if (resetToken.getUsedAt() != null || resetToken.getExpiresAt().isBefore(now)) {
            throw new BadRequestException("Invalid or expired password reset token");
        }
        User user = resetToken.getUser();
        if (!user.isEnabled()) {
            throw new UnauthorizedException("User account is disabled");
        }

        user.setPasswordHash(passwordEncoder.encode(form.getNewPassword()));
        userRepository.save(user);
        resetToken.setUsedAt(now);
        passwordResetTokenRepository.save(resetToken);
        int revokedCount = refreshTokenRepository.revokeAllActiveByUserId(user.getId());
        log.info("Completed password reset for userId={}; revoked {} active refresh tokens",
                user.getId(), revokedCount);
        return ApiResponseDto.ok(null, ServiceMessageConstants.PASSWORD_RESET_SUCCESS, 200);
    }

    @Override
    @Transactional
    public ApiResponseDto<Void> changePassword(ChangePasswordForm form) {
        if (form.getCurrentPassword().getBytes(StandardCharsets.UTF_8).length > 72
                || form.getNewPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadRequestException("Password must not exceed 72 UTF-8 bytes");
        }
        User current = SecurityUtils.getCurrentUser();
        User fresh = userRepository.findById(current.getId())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));
        if (!passwordEncoder.matches(form.getCurrentPassword(), fresh.getPasswordHash())) {
            throw new UnauthorizedException("Current password is incorrect");
        }
        if (passwordEncoder.matches(form.getNewPassword(), fresh.getPasswordHash())) {
            throw new BadRequestException("New password must be different from current password");
        }

        LocalDateTime now = LocalDateTime.now();
        fresh.setPasswordHash(passwordEncoder.encode(form.getNewPassword()));
        userRepository.save(fresh);
        passwordResetTokenRepository.invalidateActiveByUserId(fresh.getId(), now);
        int revokedCount = refreshTokenRepository.revokeAllActiveByUserId(fresh.getId());
        log.info("Changed password for userId={}; revoked {} active refresh tokens", fresh.getId(), revokedCount);
        return ApiResponseDto.ok(null, ServiceMessageConstants.PASSWORD_CHANGED, 200);
    }
}
