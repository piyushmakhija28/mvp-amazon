package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.enums.ReturnType;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotEmptyGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for submitting a customer return or exchange request on a delivered order.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReturnRequestCreateForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    private ReturnType returnType;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(min = 5, max = 300, message = FIELD_TOO_SHORT, groups = LengthGroup.class)
    private String reason;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotEmpty(message = FIELD_NOT_EMPTY, groups = NotEmptyGroup.class)
    @Size(max = 50, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private List<@NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class) @Valid ReturnLineItemForm> items;

    /**
     * Individual order line item quantity included in a return request.
     */
    @Data
    @EqualsAndHashCode(callSuper = false)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ReturnLineItemForm extends ValidationMessageConstants {

        @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
        @Positive(message = INVALID_VALUE, groups = LengthGroup.class)
        private Long orderItemId;

        @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
        @Min(value = 1, message = INVALID_VALUE, groups = LengthGroup.class)
        private Integer quantity;
    }
}
