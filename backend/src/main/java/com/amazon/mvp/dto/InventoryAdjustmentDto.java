package com.amazon.mvp.dto;

import com.amazon.mvp.enums.InventoryAdjustmentReason;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing an immutable inventory adjustment audit ledger entry.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InventoryAdjustmentDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long productId;
    private String productTitle;
    private String sku;
    private Long actorUserId;
    private String actorName;
    private InventoryAdjustmentReason reasonCode;
    private int quantityDelta;
    private int previousQuantity;
    private int newQuantity;
    private String note;
    private LocalDateTime createdAt;
}
