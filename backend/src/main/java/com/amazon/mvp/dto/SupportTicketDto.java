package com.amazon.mvp.dto;

import com.amazon.mvp.enums.SupportTicketCategory;
import com.amazon.mvp.enums.SupportTicketPriority;
import com.amazon.mvp.enums.SupportTicketStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing a customer support ticket and its conversation thread.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SupportTicketDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String ticketNumber;
    private Long userId;
    private String customerName;
    private Long orderId;
    private String orderNumber;
    private SupportTicketCategory category;
    private SupportTicketPriority priority;
    private SupportTicketStatus status;
    private String subject;
    private String resolutionNote;
    private String assignedAdminName;
    private LocalDateTime resolvedAt;
    private LocalDateTime closedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<SupportTicketMessageDto> messages;
}
