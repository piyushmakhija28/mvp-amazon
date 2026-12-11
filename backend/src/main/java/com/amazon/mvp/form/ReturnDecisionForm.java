package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.enums.ReturnStatus;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for administrative return lifecycle decisions and optional inventory restocking.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReturnDecisionForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    private ReturnStatus status;

    @Size(max = 500, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String adminNote;

    private Boolean restock;
}
