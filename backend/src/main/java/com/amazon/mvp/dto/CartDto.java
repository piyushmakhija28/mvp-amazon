package com.amazon.mvp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing the authenticated user's shopping cart and calculated totals.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CartDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private List<CartItemDto> items;
    private int totalItems;
    private BigDecimal subtotal;
    private BigDecimal estimatedGst;
    private BigDecimal deliveryFee;
    private BigDecimal grandTotal;
}
