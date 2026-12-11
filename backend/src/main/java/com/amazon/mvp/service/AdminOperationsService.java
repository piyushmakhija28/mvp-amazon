package com.amazon.mvp.service;

import com.amazon.mvp.dto.AdminReviewDto;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.InventoryAdjustmentDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.form.InventoryAdjustmentForm;
import com.amazon.mvp.form.ReviewModerationForm;

/**
 * Service contract for administrative inventory audit adjustments and review moderation.
 */
public interface AdminOperationsService {

    /**
     * Applies a reason-coded stock adjustment to a product and records an immutable ledger entry.
     *
     * @param productId target product identifier
     * @param form      validated adjustment payload
     * @return wrapped InventoryAdjustmentDto
     */
    ApiResponseDto<InventoryAdjustmentDto> adjustInventory(Long productId, InventoryAdjustmentForm form);

    /**
     * Lists paginated inventory adjustment audit entries, optionally filtered by product.
     *
     * @param productId optional product identifier filter
     * @param page      zero-based page index
     * @param size      page size
     * @return wrapped PageResponseDto of InventoryAdjustmentDto
     */
    ApiResponseDto<PageResponseDto<InventoryAdjustmentDto>> listInventoryAdjustments(
            Long productId, int page, int size);

    /**
     * Lists paginated customer reviews for administrative moderation.
     *
     * @param hidden optional visibility filter
     * @param page   zero-based page index
     * @param size   page size
     * @return wrapped PageResponseDto of AdminReviewDto
     */
    ApiResponseDto<PageResponseDto<AdminReviewDto>> listAdminReviews(Boolean hidden, int page, int size);

    /**
     * Hides or restores a customer review and recalculates its product rating aggregates.
     *
     * @param reviewId review identifier
     * @param form     validated moderation payload
     * @return wrapped updated AdminReviewDto
     */
    ApiResponseDto<AdminReviewDto> moderateReview(Long reviewId, ReviewModerationForm form);
}
