package com.amazon.mvp.form;

import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for creating a new shipping address.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class AddressCreateForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String fullName;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 20, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^\\+?[0-9]{7,15}$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String phone;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 255, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String line1;

    @Size(max = 255, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String line2;

    @Size(max = 255, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String landmark;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String city;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String state;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 6, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^[1-9][0-9]{5}$", message = INVALID_PATTERN, groups = PatternGroup.class)
    @Schema(description = "Six-digit Indian PIN code", minLength = 6, maxLength = 6,
            pattern = "^[1-9][0-9]{5}$")
    private String postalCode;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String country = "India";

    @JsonProperty("isDefault")
    private Boolean isDefault = Boolean.FALSE;
}
