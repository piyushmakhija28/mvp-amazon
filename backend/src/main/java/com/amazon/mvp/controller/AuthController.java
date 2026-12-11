package com.amazon.mvp.controller;

import com.amazon.mvp.service.AuthServices;

import com.amazon.mvp.dto.AuthChallengeDto;
import com.amazon.mvp.dto.AuthTokenDto;
import com.amazon.mvp.dto.UserDto;
import com.amazon.mvp.form.ForgotPasswordForm;
import com.amazon.mvp.form.LoginForm;
import com.amazon.mvp.form.RefreshTokenForm;
import com.amazon.mvp.form.ResendOtpForm;
import com.amazon.mvp.form.ResetPasswordForm;
import com.amazon.mvp.form.SignUpForm;
import com.amazon.mvp.form.VerifyOtpForm;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.validation.ValidationSequence;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing authentication, 2FA OTP verification, token refresh, and profile endpoints.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Registration, JWT login, simulated 2FA/OTP verification, and token refresh")
public class AuthController {

    private final AuthServices AuthServices;

    /**
     * Registers a new customer account.
     *
     * @param form validated signup request body
     * @return wrapped UserDto with HTTP 201
     */
    @PostMapping("/signup")
    @Operation(summary = "Register a new customer account")
    public ResponseEntity<ApiResponseDto<UserDto>> signUp(
            @RequestBody @Validated(ValidationSequence.class) SignUpForm form) {
        ApiResponseDto<UserDto> response = AuthServices.signUp(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Authenticates user credentials and initiates 2FA challenge if enabled.
     *
     * @param form validated login credentials
     * @return wrapped AuthChallengeDto
     */
    @PostMapping("/login")
    @Operation(summary = "Authenticate user credentials")
    public ResponseEntity<ApiResponseDto<AuthChallengeDto>> login(
            @RequestBody @Validated(ValidationSequence.class) LoginForm form) {
        ApiResponseDto<AuthChallengeDto> response = AuthServices.login(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Verifies a 6-digit 2FA OTP and issues JWT tokens.
     *
     * @param form validated OTP verification payload
     * @return wrapped AuthTokenDto
     */
    @PostMapping("/verify-2fa")
    @Operation(summary = "Verify 2FA OTP and issue JWT tokens")
    public ResponseEntity<ApiResponseDto<AuthTokenDto>> verify2fa(
            @RequestBody @Validated(ValidationSequence.class) VerifyOtpForm form) {
        ApiResponseDto<AuthTokenDto> response = AuthServices.verify2fa(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Resends a fresh simulated 2FA OTP for an active challenge.
     *
     * @param form validated resend payload
     * @return wrapped AuthChallengeDto
     */
    @PostMapping("/resend-2fa")
    @Operation(summary = "Resend simulated 2FA OTP")
    public ResponseEntity<ApiResponseDto<AuthChallengeDto>> resend2fa(
            @RequestBody @Validated(ValidationSequence.class) ResendOtpForm form) {
        ApiResponseDto<AuthChallengeDto> response = AuthServices.resend2fa(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Exchanges a valid refresh token for a new token pair.
     *
     * @param form validated refresh token payload
     * @return wrapped AuthTokenDto
     */
    @PostMapping("/refresh")
    @Operation(summary = "Refresh access token")
    public ResponseEntity<ApiResponseDto<AuthTokenDto>> refreshToken(
            @RequestBody @Validated(ValidationSequence.class) RefreshTokenForm form) {
        ApiResponseDto<AuthTokenDto> response = AuthServices.refreshToken(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Logs out the user by revoking the supplied refresh token.
     *
     * @param form validated refresh token payload
     * @return wrapped empty response
     */
    @PostMapping("/logout")
    @Operation(summary = "Logout and revoke refresh token")
    public ResponseEntity<ApiResponseDto<Void>> logout(
            @RequestBody @Validated(ValidationSequence.class) RefreshTokenForm form) {
        ApiResponseDto<Void> response = AuthServices.logout(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Initiates a non-enumerating password reset flow by emailing a single-use token if the account is active.
     *
     * @param form validated forgot-password request
     * @return wrapped empty confirmation response
     */
    @PostMapping("/forgot-password")
    @Operation(summary = "Request a password reset token")
    public ResponseEntity<ApiResponseDto<Void>> forgotPassword(
            @RequestBody @Validated(ValidationSequence.class) ForgotPasswordForm form) {
        ApiResponseDto<Void> response = AuthServices.forgotPassword(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Resets a user's password using a valid single-use reset token.
     *
     * @param form validated reset-password payload
     * @return wrapped empty confirmation response
     */
    @PostMapping("/reset-password")
    @Operation(summary = "Reset password with single-use token")
    public ResponseEntity<ApiResponseDto<Void>> resetPassword(
            @RequestBody @Validated(ValidationSequence.class) ResetPasswordForm form) {
        ApiResponseDto<Void> response = AuthServices.resetPassword(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Returns the currently authenticated user's profile.
     *
     * @return wrapped UserDto
     */
    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user profile")
    public ResponseEntity<ApiResponseDto<UserDto>> getCurrentUser() {
        ApiResponseDto<UserDto> response = AuthServices.getCurrentUser();
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }
}
