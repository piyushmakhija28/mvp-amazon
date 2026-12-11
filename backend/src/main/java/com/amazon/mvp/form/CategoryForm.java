package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for creating or updating a catalog category.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class CategoryForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(min = 2, max = 100, message = FIELD_TOO_SHORT, groups = LengthGroup.class)
    private String name;

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^$|^[a-z0-9]+(?:-[a-z0-9]+)*$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String slug;

    @Size(max = 500, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String description;

    @Min(value = 0, message = INVALID_VALUE, groups = LengthGroup.class)
    private Integer displayOrder;

    private Boolean active;
}
