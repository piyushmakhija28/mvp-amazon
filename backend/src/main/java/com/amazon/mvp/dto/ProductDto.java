package com.amazon.mvp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound full detail DTO for a single catalog product.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProductDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String sku;
    private String title;
    private String brand;
    private String description;
    private BigDecimal price;
    private BigDecimal mrp;
    private BigDecimal gstRatePercent;
    private String hsnCode;
    private int discountPercent;
    private double averageRating;
    private int reviewCount;
    private Map<Integer, Long> ratingHistogram;
    private int stockQuantity;
    private int reservedQuantity;
    private int availableStockQuantity;
    private String imageUrl;
    private List<String> galleryUrls;
    private CategoryDto category;

    @JsonProperty("isPrimeEligible")
    private boolean isPrimeEligible;

    private boolean active;
    private LocalDateTime createdAt;
}
