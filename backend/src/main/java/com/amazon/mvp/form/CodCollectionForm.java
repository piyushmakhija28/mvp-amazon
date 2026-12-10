package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** Optional external cash receipt reference for an administrator-recorded COD collection. */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class CodCollectionForm extends ValidationMessageConstants {

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^(?:|[A-Za-z0-9][A-Za-z0-9 ._/-]{0,99})$",
            message = INVALID_PATTERN, groups = PatternGroup.class)
    @Schema(description = "Optional courier or cash handover receipt reference", maxLength = 100,
            pattern = "^(?:|[A-Za-z0-9][A-Za-z0-9 ._/-]{0,99})$")
    private String reference;
}
