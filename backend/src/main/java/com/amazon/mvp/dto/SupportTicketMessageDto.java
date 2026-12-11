package com.amazon.mvp.dto;

import com.amazon.mvp.enums.Role;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing a single message in a support ticket conversation thread.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SupportTicketMessageDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long senderUserId;
    private String senderName;
    private Role senderRole;
    private String message;
    private LocalDateTime createdAt;
}
