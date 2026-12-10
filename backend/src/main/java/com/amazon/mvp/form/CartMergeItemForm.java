package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Guest cart line submitted for merge into an authenticated cart.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class CartMergeItemForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @Positive(message = INVALID_VALUE, groups = LengthGroup.class)
    private Long productId;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @Min(value = 1, message = INVALID_VALUE, groups = LengthGroup.class)
    @Max(value = 20, message = INVALID_VALUE, groups = LengthGroup.class)
    private Integer quantity;
}
