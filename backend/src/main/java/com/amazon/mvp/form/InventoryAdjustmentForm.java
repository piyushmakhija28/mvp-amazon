package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.enums.InventoryAdjustmentReason;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for recording a reason-coded stock quantity adjustment.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class InventoryAdjustmentForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    private InventoryAdjustmentReason reasonCode;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    private Integer quantityDelta;

    @Size(max = 300, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String note;

    /**
     * Ensures stock adjustments represent a non-zero quantity change.
     *
     * @return true when quantityDelta is null or non-zero
     */
    @AssertTrue(message = "Quantity delta must not be zero", groups = PatternGroup.class)
    @JsonIgnore
    public boolean isNonZeroDelta() {
        return quantityDelta == null || quantityDelta != 0;
    }
}
