package com.amazon.mvp.service;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.AuthChallengeDto;
import com.amazon.mvp.dto.AuthTokenDto;
import com.amazon.mvp.dto.UserDto;
import com.amazon.mvp.form.ChangePasswordForm;
import com.amazon.mvp.form.ForgotPasswordForm;
import com.amazon.mvp.form.LoginForm;
import com.amazon.mvp.form.RefreshTokenForm;
import com.amazon.mvp.form.ResendOtpForm;
import com.amazon.mvp.form.ResetPasswordForm;
import com.amazon.mvp.form.SignUpForm;
import com.amazon.mvp.form.UserProfileUpdateForm;
import com.amazon.mvp.form.VerifyOtpForm;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service contract handling registration, credential authentication, simulated 2FA OTP verification, and JWT token lifecycle.
 */
public interface AuthServices {

    /**
     * Registers a new customer account with BCrypt-hashed credentials.
     *
     * @param form registration details
     * @return API response containing the created UserDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<UserDto> signUp(SignUpForm form);

    /**
     * Authenticates email and password, returning either a 2FA OTP challenge or direct JWT tokens.
     *
     * @param form login credentials
     * @return API response containing AuthChallengeDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<AuthChallengeDto> login(LoginForm form);

    /**
     * Verifies a 6-digit 2FA OTP code and issues access and refresh JWT tokens.
     *
     * @param form OTP verification payload
     * @return API response containing AuthTokenDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<AuthTokenDto> verify2fa(VerifyOtpForm form);

    /**
     * Generates a fresh 6-digit OTP for an existing unconsumed 2FA challenge.
     *
     * @param form resend request containing challengeId
     * @return API response containing updated AuthChallengeDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<AuthChallengeDto> resend2fa(ResendOtpForm form);

    /**
     * Rotates a valid refresh token and issues a new access and refresh token pair.
     *
     * @param form refresh token payload
     * @return API response containing fresh AuthTokenDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<AuthTokenDto> refreshToken(RefreshTokenForm form);

    /**
     * Revokes the supplied refresh token so it can no longer be exchanged for access tokens.
     *
     * @param form refresh token payload
     * @return empty API response confirming logout
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<Void> logout(RefreshTokenForm form);

    /**
     * Returns the profile DTO of the currently authenticated user.
     *
     * @return API response containing UserDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<UserDto> getCurrentUser();

    /**
     * Updates the authenticated user's profile details and 2FA preference.
     *
     * @param form validated profile update payload
     * @return API response containing updated UserDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<UserDto> updateCurrentUserProfile(UserProfileUpdateForm form);

    /**
     * Initiates a non-enumerating password reset flow by generating and delivering a single-use token.
     *
     * @param form validated forgot-password request
     * @return generic confirmation response
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<Void> forgotPassword(ForgotPasswordForm form);

    /**
     * Validates a single-use reset token, updates the user's password, and revokes active refresh tokens.
     *
     * @param form validated reset-password request
     * @return confirmation response
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<Void> resetPassword(ResetPasswordForm form);

    /**
     * Verifies the authenticated user's current password, updates to a new password, and revokes active refresh tokens.
     *
     * @param form validated change-password request
     * @return confirmation response
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<Void> changePassword(ChangePasswordForm form);
}
