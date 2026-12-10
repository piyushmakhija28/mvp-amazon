package com.amazon.mvp.dto;

import com.amazon.mvp.dto.ProductSummaryDto;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Outbound representation of a single item in a user's wishlist.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WishlistItemDto {

    private Long id;
    private ProductSummaryDto product;
    private LocalDateTime addedAt;
}
