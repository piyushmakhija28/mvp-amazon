package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.form.OrderCreateForm.OrderItemForm;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotEmptyGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for requesting a server-authoritative checkout quote with an optional coupon code.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class OrderQuoteForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotEmpty(message = FIELD_NOT_EMPTY, groups = NotEmptyGroup.class)
    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private List<@NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class) @Valid OrderItemForm> items;

    @Size(max = 40, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String couponCode;
}
