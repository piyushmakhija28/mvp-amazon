package com.amazon.mvp.form;

import com.amazon.mvp.validation.LengthGroup;
import com.amazon.mvp.validation.NotBlankGroup;
import com.amazon.mvp.validation.NotNullGroup;
import com.amazon.mvp.validation.PatternGroup;
import com.amazon.mvp.constants.ValidationMessageConstants;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Inbound request form for creating a new catalog product.
 */
@Data
@EqualsAndHashCode(callSuper = false)
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductCreateForm extends ValidationMessageConstants {

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 64, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9._-]*$", message = INVALID_PATTERN, groups = PatternGroup.class)
    private String sku;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 255, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String title;

    @Size(max = 100, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String brand;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
    @Size(max = 10000, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String description;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @DecimalMin(value = "0.01", message = INVALID_VALUE, groups = LengthGroup.class)
    @Digits(integer = 10, fraction = 2, message = INVALID_VALUE, groups = LengthGroup.class)
    private BigDecimal price;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @DecimalMin(value = "0.01", message = INVALID_VALUE, groups = LengthGroup.class)
    @Digits(integer = 10, fraction = 2, message = INVALID_VALUE, groups = LengthGroup.class)
    private BigDecimal mrp;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @DecimalMin(value = "0.00", message = INVALID_VALUE, groups = LengthGroup.class)
    @DecimalMax(value = "100.00", message = INVALID_VALUE, groups = LengthGroup.class)
    @Digits(integer = 3, fraction = 2, message = INVALID_VALUE, groups = LengthGroup.class)
    private BigDecimal gstRatePercent = new BigDecimal("18.00");

    @Size(max = 8, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    @Pattern(regexp = "^(?:|[0-9]{4}|[0-9]{6}|[0-9]{8})$", message = INVALID_PATTERN, groups = PatternGroup.class)
    @Schema(description = "Optional numeric HSN classification (4, 6, or 8 digits); an empty value omits it",
            maxLength = 8, pattern = "^(?:|[0-9]{4}|[0-9]{6}|[0-9]{8})$")
    private String hsnCode;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @Min(value = 0, message = INVALID_VALUE, groups = LengthGroup.class)
    private Integer stockQuantity;

    @NotNull(message = FIELD_REQUIRED, groups = NotNullGroup.class)
    @Positive(message = INVALID_VALUE, groups = LengthGroup.class)
    private Long categoryId;

    @Size(max = 500, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private String imageUrl;

    @Size(max = 20, message = FIELD_TOO_LONG, groups = LengthGroup.class)
    private List<@NotBlank(message = FIELD_BLANK, groups = NotBlankGroup.class)
            @Size(max = 500, message = FIELD_TOO_LONG, groups = LengthGroup.class) String> galleryUrls;

    @JsonProperty("isPrimeEligible")
    private Boolean isPrimeEligible = Boolean.TRUE;

    @AssertTrue(message = "MRP must be greater than or equal to price", groups = LengthGroup.class)
    @JsonIgnore
    public boolean isMrpAtLeastPrice() {
        return price == null || mrp == null || mrp.compareTo(price) >= 0;
    }
}
