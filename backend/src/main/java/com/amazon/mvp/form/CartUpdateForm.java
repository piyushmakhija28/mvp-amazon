package com.amazon.mvp.form;

import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for updating the quantity of an existing cart item.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class CartUpdateForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @Min(value = 1, message = INVALID_VALUE, groups = LengthGroup.class)
    @Max(value = 20, message = INVALID_VALUE, groups = LengthGroup.class)
    private Integer quantity;
}
