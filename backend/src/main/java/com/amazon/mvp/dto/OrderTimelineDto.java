package com.amazon.mvp.dto;

import com.amazon.mvp.enums.OrderStatus;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Read-only data transfer object representing a single order lifecycle transition event.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderTimelineDto {

    private OrderStatus status;
    private String note;
    private LocalDateTime changedAt;
}
