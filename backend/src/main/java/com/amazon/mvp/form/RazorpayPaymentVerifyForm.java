package com.amazon.mvp.form;

import static com.amazon.mvp.constants.ValidationMessageConstants.FIELD_BLANK;
import static com.amazon.mvp.constants.ValidationMessageConstants.FIELD_REQUIRED;
import static com.amazon.mvp.constants.ValidationMessageConstants.FIELD_TOO_LONG;
import static com.amazon.mvp.constants.ValidationMessageConstants.INVALID_PATTERN;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.PatternGroup;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Checkout result returned by Razorpay Standard Checkout. */
@Getter
@Setter
public class RazorpayPaymentVerifyForm {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 64, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^pay_[A-Za-z0-9]+$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String razorpayPaymentId;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 64, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^order_[A-Za-z0-9]+$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String razorpayOrderId;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(min = 64, max = 64, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^[0-9a-fA-F]{64}$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String razorpaySignature;
}
