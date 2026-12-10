package com.amazon.mvp.form;

import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for updating an existing product review.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReviewUpdateForm extends ValidationMessageConstants {

    @Min(value = 1, message = INVALID_VALUE, groups = LengthGroup.class)
    @Max(value = 5, message = INVALID_VALUE, groups = LengthGroup.class)
    private Integer rating;

    @Size(max = 150, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String title;

    @Size(max = 2000, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String comment;

    @AssertTrue(message = "At least one review field must be supplied", groups = NotNullGroup.class)
    @JsonIgnore
    public boolean isUpdateFieldProvided() {
        return rating != null || title != null || comment != null;
    }

    @AssertTrue(message = "Review title and comment must not be blank when supplied", groups = NotBlankGroup.class)
    @JsonIgnore
    public boolean isSuppliedTextFieldsNonBlank() {
        return (title == null || !title.isBlank()) && (comment == null || !comment.isBlank());
    }
}
