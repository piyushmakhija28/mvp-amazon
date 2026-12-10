package com.amazon.mvp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO containing aggregate platform KPIs for the administrator dashboard.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminDashboardDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private BigDecimal totalRevenue;
    private long totalOrders;
    private long pendingOrders;
    private long totalProducts;
    private long lowStockProducts;
    @ArraySchema(maxItems = 10,
            arraySchema = @Schema(description = "Up to 10 active products with four or fewer available units, ordered by available stock then product ID"))
    private List<ProductSummaryDto> lowStockProductList;
    private long totalUsers;
}
