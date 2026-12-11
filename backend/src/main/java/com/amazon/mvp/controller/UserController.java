package com.amazon.mvp.controller;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.UserDto;
import com.amazon.mvp.form.ChangePasswordForm;
import com.amazon.mvp.form.UserProfileUpdateForm;
import com.amazon.mvp.service.AuthServices;
import com.amazon.mvp.validation.ValidationSequence;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing authenticated user profile retrieval and update endpoints.
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Authenticated customer profile management")
public class UserController {

    private final AuthServices authServices;

    /**
     * Returns the currently authenticated user's profile.
     *
     * @return wrapped UserDto
     */
    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user profile")
    public ResponseEntity<ApiResponseDto<UserDto>> getCurrentUser() {
        ApiResponseDto<UserDto> response = authServices.getCurrentUser();
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Updates the currently authenticated user's profile and 2FA preference.
     *
     * @param form validated profile update form
     * @return wrapped updated UserDto
     */
    @PutMapping("/me")
    @Operation(summary = "Update current authenticated user profile")
    public ResponseEntity<ApiResponseDto<UserDto>> updateCurrentUser(
            @RequestBody @Validated(ValidationSequence.class) UserProfileUpdateForm form) {
        ApiResponseDto<UserDto> response = authServices.updateCurrentUserProfile(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Changes the currently authenticated user's password after verifying their current password.
     *
     * @param form validated change-password payload
     * @return wrapped empty confirmation response
     */
    @PostMapping("/me/change-password")
    @Operation(summary = "Change current authenticated user's password")
    public ResponseEntity<ApiResponseDto<Void>> changePassword(
            @RequestBody @Validated(ValidationSequence.class) ChangePasswordForm form) {
        ApiResponseDto<Void> response = authServices.changePassword(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }
}
