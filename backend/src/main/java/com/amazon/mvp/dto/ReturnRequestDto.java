package com.amazon.mvp.dto;

import com.amazon.mvp.enums.ReturnStatus;
import com.amazon.mvp.enums.ReturnType;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing a customer return or exchange request and its lifecycle state.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReturnRequestDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String returnNumber;
    private Long orderId;
    private String orderNumber;
    private String customerName;
    private ReturnType returnType;
    private ReturnStatus status;
    private String reason;
    private String adminNote;
    private BigDecimal refundAmount;
    private boolean restocked;
    private List<ReturnRequestItemDto> items;
    private LocalDateTime reviewedAt;
    private LocalDateTime receivedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
}
