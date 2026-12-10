package com.amazon.mvp.form;

import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for registering a new customer account.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class SignUpForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(min = 2, max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String fullName;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 150, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Email(message = INVALID_EMAIL, groups = PatternGroup.class)
    private String email;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(min = 8, max = 72, message = FIELD_TOO_SHORT, groups = LengthGroup.class)
    private String password;

    @Size(max = 20, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^$|^\\+?[0-9]{7,15}$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String phone;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @AssertTrue(message = INVALID_VALUE, groups = PatternGroup.class)
    private Boolean dpdpConsent;

    @AssertTrue(message = "Password exceeds the supported UTF-8 byte length", groups = PatternGroup.class)
    @JsonIgnore
    public boolean isPasswordWithinBcryptLimit() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
