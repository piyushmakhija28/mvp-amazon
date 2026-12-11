package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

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
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.exception.UnauthorizedException;
import com.amazon.mvp.form.ChangePasswordForm;
import com.amazon.mvp.form.ForgotPasswordForm;
import com.amazon.mvp.form.LoginForm;
import com.amazon.mvp.form.RefreshTokenForm;
import com.amazon.mvp.form.ResendOtpForm;
import com.amazon.mvp.form.ResetPasswordForm;
import com.amazon.mvp.form.SignUpForm;
import com.amazon.mvp.form.VerifyOtpForm;
import com.amazon.mvp.repository.PasswordResetTokenRepository;
import com.amazon.mvp.repository.RefreshTokenRepository;
import com.amazon.mvp.repository.TwoFactorChallengeRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.CustomUserDetails;
import com.amazon.mvp.security.JwtService;
import com.amazon.mvp.security.TokenHash;
import com.amazon.mvp.service.OtpDeliveryService;
import com.amazon.mvp.service.OtpDeliveryRequest;
import com.amazon.mvp.service.PasswordResetDeliveryService;
import com.amazon.mvp.enums.OtpDeliveryReferenceType;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Triad unit tests for {@link AuthServicesImpl} covering registration, login, 2FA, and JWT refresh flows.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AuthServicesImpl Unit Tests")
class AuthServicesImplUnitTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private TwoFactorChallengeRepository challengeRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private OtpDeliveryService otpDeliveryService;

    @Mock
    private PasswordResetDeliveryService passwordResetDeliveryService;

    private AuthServicesImpl authService;
    private User sampleUser;

    /**
     * Initializes the service under test and sample domain user before each test.
     */
    @BeforeEach
    void setUp() {
        authService = new AuthServicesImpl(
                userRepository,
                challengeRepository,
                refreshTokenRepository,
                passwordResetTokenRepository,
                passwordEncoder,
                jwtService,
                604800L,
                true,
                otpDeliveryService,
                passwordResetDeliveryService);

        sampleUser = User.builder()
                .id(1L)
                .fullName("Aarav Sharma")
                .email("aarav@example.com")
                .passwordHash("$2a$10$hashed")
                .phone("9876543210")
                .role(Role.CUSTOMER)
                .twoFactorEnabled(true)
                .enabled(true)
                .build();
    }

    /**
     * Clears the Spring Security context after each test.
     */
    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Verifies successful registration normalizes email, encodes password, and returns HTTP 201.
     */
    @Test
    @DisplayName("should register new customer and return 201 on valid signUp")
    void shouldRegisterNewCustomerOnSignUp() {
        SignUpForm form = new SignUpForm();
        form.setFullName("  Aarav Sharma ");
        form.setEmail("  Aarav@Example.com ");
        form.setPassword("Secret@123");
        form.setDpdpConsent(true);
        form.setPhone(" 9876543210 ");

        given(userRepository.existsByEmailIgnoreCase("aarav@example.com")).willReturn(false);
        given(passwordEncoder.encode("Secret@123")).willReturn("encoded-hash");
        given(userRepository.save(any(User.class))).willReturn(sampleUser);

        ApiResponseDto<UserDto> response = authService.signUp(form);

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getData().getEmail()).isEqualTo("aarav@example.com");
        assertThat(response.getData().getRole()).isEqualTo(Role.CUSTOMER);
        then(userRepository).should().save(any(User.class));
    }

    /**
     * Verifies duplicate email registration throws BusinessConflictException without saving.
     */
    @Test
    @DisplayName("should throw BusinessConflictException when email already exists on signUp")
    void shouldThrowConflictWhenEmailAlreadyExists() {
        SignUpForm form = new SignUpForm();
        form.setFullName("Aarav Sharma");
        form.setEmail("aarav@example.com");
        form.setPassword("Secret@123");
        form.setDpdpConsent(true);

        given(userRepository.existsByEmailIgnoreCase("aarav@example.com")).willReturn(true);

        assertThatThrownBy(() -> authService.signUp(form))
                .isInstanceOf(BusinessConflictException.class)
                .hasMessageContaining("already exists");

        then(userRepository).should(never()).save(any());
    }

    /**
     * Verifies login returns a 2FA challenge with dev OTP hint when twoFactorEnabled is true.
     */
    @Test
    @DisplayName("should return 2FA challenge when twoFactorEnabled is true on login")
    void shouldReturn2faChallengeOnLogin() {
        LoginForm form = new LoginForm();
        form.setEmail("aarav@example.com");
        form.setPassword("Secret@123");

        TwoFactorChallenge savedChallenge = TwoFactorChallenge.builder()
                .id("challenge-123")
                .user(sampleUser)
                .otpHash("encoded-123456")
                .rawOtpCode("123456")
                .expiresAt(LocalDateTime.now().plusMinutes(5))
                .consumed(false)
                .build();

        given(userRepository.findByEmailIgnoreCase("aarav@example.com")).willReturn(Optional.of(sampleUser));
        given(passwordEncoder.matches("Secret@123", sampleUser.getPasswordHash())).willReturn(true);
        given(passwordEncoder.encode(any(String.class))).willReturn("bcrypt-hash");
        given(challengeRepository.save(any(TwoFactorChallenge.class))).willReturn(savedChallenge);

        ApiResponseDto<AuthChallengeDto> response = authService.login(form);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().isRequires2fa()).isTrue();
        assertThat(response.getData().getChallengeId()).isEqualTo("challenge-123");
        assertThat(response.getData().getDevOtpHint()).matches("\\d{6}");
        org.mockito.ArgumentCaptor<OtpDeliveryRequest> delivery = org.mockito.ArgumentCaptor.forClass(OtpDeliveryRequest.class);
        then(otpDeliveryService).should().send(delivery.capture());
        assertThat(delivery.getValue().recipient()).isEqualTo(sampleUser.getEmail());
        assertThat(delivery.getValue().purpose()).isEqualTo("sign in");
        assertThat(delivery.getValue().code()).matches("\\d{6}");
        assertThat(delivery.getValue().referenceType()).isEqualTo(OtpDeliveryReferenceType.TWO_FACTOR_CHALLENGE);
        assertThat(delivery.getValue().referenceId()).isEqualTo("challenge-123");
        assertThat(delivery.getValue().expectedCodeHash()).isEqualTo("encoded-123456");
    }

    /**
     * Verifies login issues JWT tokens directly when twoFactorEnabled is false.
     */
    @Test
    @DisplayName("should issue tokens directly when twoFactorEnabled is false on login")
    void shouldIssueTokensDirectlyWhen2faDisabled() {
        sampleUser.setTwoFactorEnabled(false);
        LoginForm form = new LoginForm();
        form.setEmail("aarav@example.com");
        form.setPassword("Secret@123");

        given(userRepository.findByEmailIgnoreCase("aarav@example.com")).willReturn(Optional.of(sampleUser));
        given(passwordEncoder.matches("Secret@123", sampleUser.getPasswordHash())).willReturn(true);
        given(jwtService.generateAccessToken(sampleUser)).willReturn("jwt-access-token");
        given(jwtService.getAccessExpirationSeconds()).willReturn(3600);

        ApiResponseDto<AuthChallengeDto> response = authService.login(form);

        assertThat(response.getData().isRequires2fa()).isFalse();
        assertThat(response.getData().getTokens().getAccessToken()).isEqualTo("jwt-access-token");
        then(refreshTokenRepository).should().save(any(RefreshToken.class));
    }

    /**
     * Verifies login rejects disabled accounts with UnauthorizedException.
     */
    @Test
    @DisplayName("should throw UnauthorizedException when user account is disabled")
    void shouldThrowUnauthorizedWhenAccountDisabled() {
        sampleUser.setEnabled(false);
        LoginForm form = new LoginForm();
        form.setEmail("aarav@example.com");
        form.setPassword("Secret@123");

        given(userRepository.findByEmailIgnoreCase("aarav@example.com")).willReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> authService.login(form))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("disabled");
    }

    /**
     * Verifies login rejects wrong password with UnauthorizedException.
     */
    @Test
    @DisplayName("should throw UnauthorizedException when password does not match")
    void shouldThrowUnauthorizedWhenPasswordInvalid() {
        LoginForm form = new LoginForm();
        form.setEmail("aarav@example.com");
        form.setPassword("WrongPass");

        given(userRepository.findByEmailIgnoreCase("aarav@example.com")).willReturn(Optional.of(sampleUser));
        given(passwordEncoder.matches("WrongPass", sampleUser.getPasswordHash())).willReturn(false);

        assertThatThrownBy(() -> authService.login(form))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Invalid email or password");
    }

    /**
     * Verifies valid OTP verification consumes challenge and returns JWT access and refresh tokens.
     */
    @Test
    @DisplayName("should consume challenge and issue tokens on valid 2FA OTP")
    void shouldVerify2faAndIssueTokens() {
        TwoFactorChallenge challenge = TwoFactorChallenge.builder()
                .id("chal-1")
                .user(sampleUser)
                .otpHash("encoded-654321")
                .expiresAt(LocalDateTime.now().plusMinutes(4))
                .consumed(false)
                .build();

        VerifyOtpForm form = new VerifyOtpForm();
        form.setChallengeId("chal-1");
        form.setOtpCode("654321");

        given(challengeRepository.findByIdForUpdate("chal-1")).willReturn(Optional.of(challenge));
        given(userRepository.findByIdForUpdate(1L)).willReturn(Optional.of(sampleUser));
        given(passwordEncoder.matches("654321", "encoded-654321")).willReturn(true);
        given(jwtService.generateAccessToken(sampleUser)).willReturn("access-jwt");
        given(jwtService.getAccessExpirationSeconds()).willReturn(3600);

        ApiResponseDto<AuthTokenDto> response = authService.verify2fa(form);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getAccessToken()).isEqualTo("access-jwt");
        assertThat(challenge.isConsumed()).isTrue();
        then(challengeRepository).should().save(challenge);
    }

    /**
     * Verifies expired 2FA challenge throws UnauthorizedException.
     */
    @Test
    @DisplayName("should throw UnauthorizedException when 2FA challenge is expired")
    void shouldThrowUnauthorizedWhen2faExpired() {
        TwoFactorChallenge expired = TwoFactorChallenge.builder()
                .id("chal-exp")
                .user(sampleUser)
                .otpHash("encoded-654321")
                .expiresAt(LocalDateTime.now().minusMinutes(1))
                .consumed(false)
                .build();

        VerifyOtpForm form = new VerifyOtpForm();
        form.setChallengeId("chal-exp");
        form.setOtpCode("654321");

        given(challengeRepository.findByIdForUpdate("chal-exp")).willReturn(Optional.of(expired));
        given(userRepository.findByIdForUpdate(1L)).willReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> authService.verify2fa(form))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("expired");
    }

    /**
     * Verifies resending OTP for an unknown challenge throws ResourceNotFoundException.
     */
    @Test
    @DisplayName("should throw ResourceNotFoundException when resending unknown 2FA challenge")
    void shouldThrowNotFoundOnResendUnknownChallenge() {
        ResendOtpForm form = new ResendOtpForm();
        form.setChallengeId("missing-id");

        given(challengeRepository.findByIdForUpdate("missing-id")).willReturn(Optional.empty());

        assertThatThrownBy(() -> authService.resend2fa(form))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    /**
     * Verifies valid refresh token rotation revokes the old token and issues a new pair.
     */
    @Test
    @DisplayName("should rotate refresh token and issue new access token")
    void shouldRotateRefreshToken() {
        RefreshToken existing = RefreshToken.builder()
                .tokenHash(TokenHash.sha256("old-refresh"))
                .user(sampleUser)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .revoked(false)
                .build();

        RefreshTokenForm form = new RefreshTokenForm();
        form.setRefreshToken("old-refresh");

        given(refreshTokenRepository.findByTokenHashForUpdate(TokenHash.sha256("old-refresh"))).willReturn(Optional.of(existing));
        given(jwtService.generateAccessToken(sampleUser)).willReturn("new-access-jwt");
        given(jwtService.getAccessExpirationSeconds()).willReturn(3600);

        ApiResponseDto<AuthTokenDto> response = authService.refreshToken(form);

        assertThat(existing.isRevoked()).isTrue();
        assertThat(response.getData().getAccessToken()).isEqualTo("new-access-jwt");
        then(refreshTokenRepository).should().save(existing);
    }

    /**
     * Verifies revoked refresh token throws UnauthorizedException.
     */
    @Test
    @DisplayName("should throw UnauthorizedException when refresh token is revoked")
    void shouldReturnUnauthorizedWhenRefreshTokenRevokedAndRevokeTokenFamily() {
        RefreshToken revoked = RefreshToken.builder()
                .tokenHash(TokenHash.sha256("revoked-token"))
                .user(sampleUser)
                .expiresAt(LocalDateTime.now().plusDays(1))
                .revoked(true)
                .build();

        RefreshTokenForm form = new RefreshTokenForm();
        form.setRefreshToken("revoked-token");

        given(refreshTokenRepository.findByTokenHashForUpdate(TokenHash.sha256("revoked-token"))).willReturn(Optional.of(revoked));
        given(refreshTokenRepository.revokeAllActiveByUserId(sampleUser.getId())).willReturn(2);

        ApiResponseDto<AuthTokenDto> response = authService.refreshToken(form);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getMessage()).contains("revoked");
        then(refreshTokenRepository).should().revokeAllActiveByUserId(sampleUser.getId());
    }

    /**
     * Verifies getCurrentUser fetches fresh profile from repository for the authenticated principal.
     */
    @Test
    @DisplayName("should return current user profile when authenticated")
    void shouldReturnCurrentUserProfile() {
        CustomUserDetails details = new CustomUserDetails(sampleUser);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));

        given(userRepository.findById(1L)).willReturn(Optional.of(sampleUser));

        ApiResponseDto<UserDto> response = authService.getCurrentUser();

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getFullName()).isEqualTo("Aarav Sharma");
    }

    /**
     * Verifies forgotPassword issues and delivers a hashed reset token for active users.
     */
    @Test
    @DisplayName("should issue hashed reset token and queue delivery for active user")
    void shouldIssueResetTokenOnForgotPassword() {
        ForgotPasswordForm form = new ForgotPasswordForm();
        form.setEmail("AARAV@example.com");

        given(userRepository.findByEmailIgnoreCase("aarav@example.com")).willReturn(Optional.of(sampleUser));

        ApiResponseDto<Void> response = authService.forgotPassword(form);

        assertThat(response.getStatus()).isEqualTo(200);
        then(passwordResetTokenRepository).should().invalidateActiveByUserId(any(), any());
        then(passwordResetTokenRepository).should().save(any(PasswordResetToken.class));
        then(passwordResetDeliveryService).should().sendPasswordResetToken(any(), any(), any());
    }

    /**
     * Verifies forgotPassword returns 200 without leaking account existence for unknown emails.
     */
    @Test
    @DisplayName("should return 200 without sending token for unknown email")
    void shouldNotEnumerateUnknownEmailOnForgotPassword() {
        ForgotPasswordForm form = new ForgotPasswordForm();
        form.setEmail("missing@example.com");

        given(userRepository.findByEmailIgnoreCase("missing@example.com")).willReturn(Optional.empty());

        ApiResponseDto<Void> response = authService.forgotPassword(form);

        assertThat(response.getStatus()).isEqualTo(200);
        then(passwordResetTokenRepository).should(never()).save(any());
        then(passwordResetDeliveryService).should(never()).sendPasswordResetToken(any(), any(), any());
    }

    /**
     * Verifies resetPassword updates the password, marks token used, and revokes active refresh tokens.
     */
    @Test
    @DisplayName("should reset password and revoke refresh tokens on valid reset token")
    void shouldResetPasswordWithValidToken() {
        String rawToken = "valid-reset-token-123456";
        PasswordResetToken stored = PasswordResetToken.builder()
                .id(10L)
                .user(sampleUser)
                .tokenHash(TokenHash.sha256(rawToken))
                .expiresAt(LocalDateTime.now().plusMinutes(10))
                .build();
        ResetPasswordForm form = new ResetPasswordForm();
        form.setToken(rawToken);
        form.setNewPassword("NewSecure@123");

        given(passwordResetTokenRepository.findByTokenHashForUpdate(TokenHash.sha256(rawToken)))
                .willReturn(Optional.of(stored));
        given(passwordEncoder.encode("NewSecure@123")).willReturn("$2a$10$newhash");
        given(refreshTokenRepository.revokeAllActiveByUserId(1L)).willReturn(1);

        ApiResponseDto<Void> response = authService.resetPassword(form);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(stored.getUsedAt()).isNotNull();
        assertThat(sampleUser.getPasswordHash()).isEqualTo("$2a$10$newhash");
        then(refreshTokenRepository).should().revokeAllActiveByUserId(1L);
    }

    /**
     * Verifies resetPassword rejects expired or already-used tokens.
     */
    @Test
    @DisplayName("should reject expired password reset token")
    void shouldRejectExpiredResetToken() {
        String rawToken = "expired-reset-token-1234";
        PasswordResetToken expired = PasswordResetToken.builder()
                .id(11L)
                .user(sampleUser)
                .tokenHash(TokenHash.sha256(rawToken))
                .expiresAt(LocalDateTime.now().minusMinutes(1))
                .build();
        ResetPasswordForm form = new ResetPasswordForm();
        form.setToken(rawToken);
        form.setNewPassword("NewSecure@123");

        given(passwordResetTokenRepository.findByTokenHashForUpdate(TokenHash.sha256(rawToken)))
                .willReturn(Optional.of(expired));

        assertThatThrownBy(() -> authService.resetPassword(form))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid or expired");
    }

    /**
     * Verifies changePassword updates the password and revokes active refresh tokens when current password matches.
     */
    @Test
    @DisplayName("should change password and revoke refresh tokens when current password is valid")
    void shouldChangePasswordWhenAuthenticated() {
        CustomUserDetails details = new CustomUserDetails(sampleUser);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));

        ChangePasswordForm form = new ChangePasswordForm();
        form.setCurrentPassword("OldPass@123");
        form.setNewPassword("NewPass@123");

        given(userRepository.findById(1L)).willReturn(Optional.of(sampleUser));
        given(passwordEncoder.matches("OldPass@123", "$2a$10$hashed")).willReturn(true);
        given(passwordEncoder.matches("NewPass@123", "$2a$10$hashed")).willReturn(false);
        given(passwordEncoder.encode("NewPass@123")).willReturn("$2a$10$new");

        ApiResponseDto<Void> response = authService.changePassword(form);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(sampleUser.getPasswordHash()).isEqualTo("$2a$10$new");
        then(refreshTokenRepository).should().revokeAllActiveByUserId(1L);
    }

    /**
     * Verifies changePassword rejects an incorrect current password with UnauthorizedException.
     */
    @Test
    @DisplayName("should reject changePassword when current password is incorrect")
    void shouldRejectWrongCurrentPassword() {
        CustomUserDetails details = new CustomUserDetails(sampleUser);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));

        ChangePasswordForm form = new ChangePasswordForm();
        form.setCurrentPassword("WrongPass@123");
        form.setNewPassword("NewPass@123");

        given(userRepository.findById(1L)).willReturn(Optional.of(sampleUser));
        given(passwordEncoder.matches("WrongPass@123", "$2a$10$hashed")).willReturn(false);

        assertThatThrownBy(() -> authService.changePassword(form))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("Current password is incorrect");
        then(userRepository).should(never()).save(any());
    }
}
