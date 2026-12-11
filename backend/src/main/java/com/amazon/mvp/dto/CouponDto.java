package com.amazon.mvp.dto;

import com.amazon.mvp.enums.DiscountType;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing a promotional coupon configuration.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CouponDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String code;
    private String description;
    private DiscountType discountType;
    private BigDecimal discountValue;
    private BigDecimal maxDiscountAmount;
    private BigDecimal minOrderSubtotal;
    private Integer usageLimit;
    private int usedCount;
    private LocalDateTime validFrom;
    private LocalDateTime validUntil;
    private boolean active;
    private LocalDateTime createdAt;
}
