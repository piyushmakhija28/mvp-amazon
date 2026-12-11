package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for changing an authenticated user's password.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ChangePasswordForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 72, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String currentPassword;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(min = 8, max = 72, message = FIELD_TOO_SHORT, groups = LengthGroup.class)
    private String newPassword;

    /**
     * Validates that the current password fits within BCrypt's 72-byte UTF-8 input limit.
     *
     * @return true when null or at most 72 UTF-8 bytes
     */
    @AssertTrue(message = "Password exceeds the supported UTF-8 byte length", groups = PatternGroup.class)
    @JsonIgnore
    public boolean isCurrentPasswordWithinBcryptLimit() {
        return currentPassword == null || currentPassword.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    /**
     * Validates that the new password fits within BCrypt's 72-byte UTF-8 input limit.
     *
     * @return true when null or at most 72 UTF-8 bytes
     */
    @AssertTrue(message = "Password exceeds the supported UTF-8 byte length", groups = PatternGroup.class)
    @JsonIgnore
    public boolean isNewPasswordWithinBcryptLimit() {
        return newPassword == null || newPassword.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
