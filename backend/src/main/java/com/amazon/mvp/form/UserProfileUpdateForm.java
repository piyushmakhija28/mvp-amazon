package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for updating the authenticated user's profile settings.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserProfileUpdateForm extends ValidationMessageConstants {

    @Size(min = 2, max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^(?=.*\\S).+$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String fullName;

    @Size(max = 20, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^$|^\\+?[0-9]{7,15}$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String phone;

    private Boolean twoFactorEnabled;

    @Size(max = 72, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String currentPassword;
}
