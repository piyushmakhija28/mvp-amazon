package com.amazon.mvp.form;

import com.amazon.mvp.constants.ValidationMessageConstants;
import com.amazon.mvp.enums.DiscountType;
import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Inbound request form for creating or updating a promotional coupon.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class CouponForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(min = 3, max = 40, message = FIELD_TOO_SHORT, groups = LengthGroup.class)
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String code;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(min = 3, max = 300, message = FIELD_TOO_SHORT, groups = LengthGroup.class)
    private String description;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    private DiscountType discountType;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @DecimalMin(value = "0.01", message = INVALID_VALUE, groups = LengthGroup.class)
    private BigDecimal discountValue;

    @DecimalMin(value = "0.01", message = INVALID_VALUE, groups = LengthGroup.class)
    private BigDecimal maxDiscountAmount;

    @DecimalMin(value = "0.00", message = INVALID_VALUE, groups = LengthGroup.class)
    private BigDecimal minOrderSubtotal;

    @Min(value = 1, message = INVALID_VALUE, groups = LengthGroup.class)
    private Integer usageLimit;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    private LocalDateTime validFrom;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    private LocalDateTime validUntil;

    private Boolean active;
}
