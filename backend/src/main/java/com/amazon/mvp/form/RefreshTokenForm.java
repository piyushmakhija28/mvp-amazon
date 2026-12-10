package com.amazon.mvp.form;

import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import com.amazon.mvp.validation.LengthGroup;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for refreshing or revoking a JWT refresh token.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class RefreshTokenForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 512, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String refreshToken;
}
