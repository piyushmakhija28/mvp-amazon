package com.amazon.mvp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound summary DTO for product search, listing, and wishlist cards.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProductSummaryDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String sku;
    private String title;
    private String brand;
    private BigDecimal price;
    private BigDecimal mrp;
    private int discountPercent;
    private double averageRating;
    private int reviewCount;
    private int stockQuantity;
    private int availableStockQuantity;
    private String imageUrl;
    private String categoryName;

    @JsonProperty("isPrimeEligible")
    private boolean isPrimeEligible;
}
