package com.amazon.mvp.form;

import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.enums.PaymentMethod;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for initiating a simulated payment transaction.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class PaymentInitiateForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @Positive(message = INVALID_VALUE, groups = LengthGroup.class)
    private Long orderId;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    private PaymentMethod paymentMethod;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^[A-Za-z0-9._:-]+$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String idempotencyKey;

    @Pattern(regexp = "^[0-9]{4}$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String cardLast4;

    @Size(max = 30, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String cardNetwork;

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String upiId;

    @Size(max = 30, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String bankCode;

    @AssertTrue(message = "Payment instrument details are invalid for the selected payment method", groups = PatternGroup.class)
    @JsonIgnore
    public boolean isInstrumentDetailsValid() {
        if (paymentMethod == null) {
            return true;
        }
        return switch (paymentMethod) {
            case CARD -> (cardLast4 == null || cardLast4.matches("[0-9]{4}"))
                    && (cardNetwork == null || cardNetwork.trim().matches("[A-Za-z0-9 -]{1,30}"));
            case UPI -> upiId == null || upiId.trim().matches("[A-Za-z0-9._-]{2,50}@[A-Za-z0-9.-]{2,50}");
            case NET_BANKING -> bankCode == null || bankCode.trim().matches("[A-Za-z0-9_-]{2,30}");
            case COD -> true;
        };
    }

    /** Simulator instrument fields are required only when no hosted provider collects them securely. */
    @JsonIgnore
    public boolean hasValidSimulatorInstrumentDetails() {
        if (!isInstrumentDetailsValid() || paymentMethod == null) {
            return false;
        }
        return switch (paymentMethod) {
            case CARD -> cardLast4 != null && cardLast4.matches("[0-9]{4}");
            case UPI -> upiId != null && upiId.trim().matches("[A-Za-z0-9._-]{2,50}@[A-Za-z0-9.-]{2,50}");
            case NET_BANKING -> bankCode != null && bankCode.trim().matches("[A-Za-z0-9_-]{2,30}");
            case COD -> true;
        };
    }
}
