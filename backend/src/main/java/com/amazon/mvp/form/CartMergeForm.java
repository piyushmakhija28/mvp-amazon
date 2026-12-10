package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.validation.NotEmptyGroup;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound guest cart payload to merge after authentication.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class CartMergeForm extends ValidationMessageConstants {

    /** Optional client-generated idempotency key; clients must reuse it for retries of the same merge. */
    @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-8][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$",
            message = INVALID_VALUE, groups = LengthGroup.class)
    private String mergeId;

    @NotEmpty(message = FIELD_REQUIRED, groups = NotEmptyGroup.class)
    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private List<@NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class) @Valid CartMergeItemForm> items;
}
