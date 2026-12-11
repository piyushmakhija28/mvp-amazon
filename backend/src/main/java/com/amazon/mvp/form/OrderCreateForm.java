package com.amazon.mvp.form;

import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotEmptyGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for placing a new customer order with shipping details and line items.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class OrderCreateForm extends ValidationMessageConstants {

    /** Optional saved address reference; when supplied, checkout snapshots the owner's persisted address. */
    @Positive(message = INVALID_VALUE, groups = LengthGroup.class)
    private Long addressId;

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String shippingFullName;

    @Size(max = 20, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^\\+?[0-9]{7,15}$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String shippingPhone;

    @Size(max = 255, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String shippingLine1;

    @Size(max = 255, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String shippingLine2;

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String shippingCity;

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String shippingState;

    @Size(min = 6, max = 6, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^[1-9][0-9]{5}$", message = INVALID_PATTERN, groups = PatternGroup.class)
    @Schema(description = "Six-digit Indian PIN code", minLength = 6, maxLength = 6,
            pattern = "^[1-9][0-9]{5}$")
    private String shippingPostalCode;

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String shippingCountry = "India";

    @Size(max = 500, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String deliveryNotes;

    @Size(max = 40, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String couponCode;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotEmpty(message = FIELD_NOT_EMPTY, groups = NotEmptyGroup.class)
    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private List<@NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class) @Valid OrderItemForm> items;

    /** Requires either an owned saved-address reference or a complete inline shipping address. */
    @jakarta.validation.constraints.AssertTrue(
            message = "A saved address ID or complete shipping address is required",
            groups = NotNullGroup.class)
    @JsonIgnore
    public boolean isShippingAddressProvided() {
        return addressId != null || hasText(shippingFullName) && hasText(shippingPhone)
                && hasText(shippingLine1) && hasText(shippingCity) && hasText(shippingState)
                && hasText(shippingPostalCode) && hasText(shippingCountry);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /**
     * Line item entry specifying product identifier and requested quantity.
     */
    @Data
    @EqualsAndHashCode(callSuper = false)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class OrderItemForm extends ValidationMessageConstants {

        @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
        @Positive(message = INVALID_VALUE, groups = LengthGroup.class)
        private Long productId;

        @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
        @Min(value = 1, message = INVALID_VALUE, groups = LengthGroup.class)
        @Max(value = 20, message = INVALID_VALUE, groups = LengthGroup.class)
        private Integer quantity;
    }
}
