package com.amazon.mvp.form;

import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for verifying a simulated payment OTP and outcome.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class PaymentVerifyForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 64, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String transactionId;

    @Pattern(regexp = "^[0-9]{6}$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String otpCode;

    @Pattern(regexp = "^(SUCCESS|FAILED)$", message = INVALID_PATTERN, groups = PatternGroup.class)
    @JsonAlias("simulatedOutcome")
    private String simulateOutcome;
}
