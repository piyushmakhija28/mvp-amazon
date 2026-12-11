package com.amazon.mvp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing an individual returned item line within a {@link ReturnRequestDto}.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReturnRequestItemDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long orderItemId;
    private Long productId;
    private String productTitle;
    private String sku;
    private int quantity;
    private BigDecimal refundAmount;
}
