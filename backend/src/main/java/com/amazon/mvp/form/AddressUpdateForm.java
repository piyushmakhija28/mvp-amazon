package com.amazon.mvp.form;

import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.AssertTrue;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for updating an existing shipping address.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class AddressUpdateForm extends ValidationMessageConstants {

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String fullName;

    @Size(max = 20, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^\\+?[0-9]{7,15}$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String phone;

    @Size(max = 255, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String line1;

    @Size(max = 255, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String line2;

    @Size(max = 255, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String landmark;

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String city;

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String state;

    @Size(max = 6, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^[1-9][0-9]{5}$", message = INVALID_PATTERN, groups = PatternGroup.class)
    @Schema(description = "Six-digit Indian PIN code", minLength = 6, maxLength = 6,
            pattern = "^[1-9][0-9]{5}$")
    private String postalCode;

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String country;

    @JsonProperty("isDefault")
    private Boolean isDefault;

    @AssertTrue(message = "At least one address field must be supplied", groups = NotNullGroup.class)
    @JsonIgnore
    public boolean isUpdateFieldProvided() {
        return fullName != null || phone != null || line1 != null || line2 != null || landmark != null
                || city != null || state != null || postalCode != null || country != null || isDefault != null;
    }

    @AssertTrue(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @JsonIgnore
    public boolean isSuppliedRequiredTextNonBlank() {
        return (fullName == null || !fullName.isBlank()) && (phone == null || !phone.isBlank())
                && (line1 == null || !line1.isBlank()) && (city == null || !city.isBlank())
                && (state == null || !state.isBlank()) && (postalCode == null || !postalCode.isBlank())
                && (country == null || !country.isBlank());
    }
}
