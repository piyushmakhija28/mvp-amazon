package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for initiating a password reset email flow.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ForgotPasswordForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 150, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Email(message = INVALID_EMAIL, groups = PatternGroup.class)
    private String email;
}
