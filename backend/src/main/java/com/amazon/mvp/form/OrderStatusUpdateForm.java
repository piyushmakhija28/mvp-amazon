package com.amazon.mvp.form;

import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.enums.OrderStatus;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for updating an order's fulfillment status.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class OrderStatusUpdateForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    private OrderStatus status;

    @Size(max = 500, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String note;

    @Size(max = 80, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String shippingCarrier;

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String trackingNumber;

    @Size(max = 500, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^$|^https?://.+$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String trackingUrl;
}
