package com.amazon.mvp.form;

import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for submitting a new product review.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReviewCreateForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @Min(value = 1, message = INVALID_VALUE, groups = LengthGroup.class)
    @Max(value = 5, message = INVALID_VALUE, groups = LengthGroup.class)
    private Integer rating;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 150, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String title;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 2000, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String comment;
}
