package com.amazon.mvp.form;

import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for saving a product to the user's wishlist.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class WishlistItemCreateForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @Positive(message = INVALID_VALUE, groups = LengthGroup.class)
    private Long productId;
}
