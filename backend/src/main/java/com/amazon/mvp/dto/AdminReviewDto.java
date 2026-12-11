package com.amazon.mvp.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Outbound DTO representing a customer review in the administrative moderation queue.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminReviewDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long productId;
    private String productTitle;
    private Long userId;
    private String authorName;
    private int rating;
    private String title;
    private String comment;
    private boolean verifiedPurchase;
    private boolean hidden;
    private String moderationReason;
    private LocalDateTime moderatedAt;
    private LocalDateTime createdAt;
}
