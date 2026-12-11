package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.AdminReviewDto;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.InventoryAdjustmentDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.entity.InventoryAdjustment;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.Review;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.InventoryAdjustmentForm;
import com.amazon.mvp.form.ReviewModerationForm;
import com.amazon.mvp.repository.InventoryAdjustmentRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.ReviewRepository;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.AdminOperationsService;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service implementation for administrative inventory audit adjustments and review moderation.
 */
@Service
@RequiredArgsConstructor
public class AdminOperationsServiceImpl implements AdminOperationsService {

    private static final int MAX_PAGE_SIZE = 50;

    private final ProductRepository productRepository;
    private final InventoryAdjustmentRepository inventoryAdjustmentRepository;
    private final ReviewRepository reviewRepository;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public ApiResponseDto<InventoryAdjustmentDto> adjustInventory(
            Long productId, InventoryAdjustmentForm form) {
        User actor = SecurityUtils.getCurrentUser();
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

        int previousQuantity = product.getStockQuantity();
        int newQuantity = previousQuantity + form.getQuantityDelta();
        if (newQuantity < 0) {
            throw new BadRequestException(
                    "Insufficient stock for adjustment on product: " + product.getTitle());
        }

        product.setStockQuantity(newQuantity);
        productRepository.save(product);

        String normalizedNote = form.getNote() == null || form.getNote().isBlank()
                ? null
                : form.getNote().trim();

        InventoryAdjustment adjustment = InventoryAdjustment.builder()
                .product(product)
                .actor(actor)
                .reasonCode(form.getReasonCode())
                .quantityDelta(form.getQuantityDelta())
                .previousQuantity(previousQuantity)
                .newQuantity(newQuantity)
                .note(normalizedNote)
                .build();

        InventoryAdjustment saved = inventoryAdjustmentRepository.save(adjustment);
        return ApiResponseDto.ok(
                toInventoryAdjustmentDto(saved),
                ServiceMessageConstants.INVENTORY_ADJUSTED,
                HttpStatus.CREATED.value());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<PageResponseDto<InventoryAdjustmentDto>> listInventoryAdjustments(
            Long productId, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), MAX_PAGE_SIZE));

        Page<InventoryAdjustmentDto> adjustments = (productId != null
                ? inventoryAdjustmentRepository.findByProductIdOrderByCreatedAtDescIdDesc(productId, pageable)
                : inventoryAdjustmentRepository.findAllByOrderByCreatedAtDescIdDesc(pageable))
                .map(this::toInventoryAdjustmentDto);

        return ApiResponseDto.ok(
                PageResponseDto.from(adjustments),
                ServiceMessageConstants.INVENTORY_ADJUSTMENTS_FETCHED,
                HttpStatus.OK.value());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public ApiResponseDto<PageResponseDto<AdminReviewDto>> listAdminReviews(
            Boolean hidden, int page, int size) {
        Pageable pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), MAX_PAGE_SIZE));

        Page<AdminReviewDto> reviews = (hidden != null
                ? reviewRepository.findByHiddenOrderByCreatedAtDescIdDesc(hidden, pageable)
                : reviewRepository.findAllByOrderByCreatedAtDescIdDesc(pageable))
                .map(this::toAdminReviewDto);

        return ApiResponseDto.ok(
                PageResponseDto.from(reviews),
                ServiceMessageConstants.ADMIN_REVIEWS_FETCHED,
                HttpStatus.OK.value());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public ApiResponseDto<AdminReviewDto> moderateReview(Long reviewId, ReviewModerationForm form) {
        User moderator = SecurityUtils.getCurrentUser();
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found: " + reviewId));

        boolean hide = Boolean.TRUE.equals(form.getHidden());
        String reason = form.getModerationReason() == null || form.getModerationReason().isBlank()
                ? null
                : form.getModerationReason().trim();
        if (hide && reason == null) {
            throw new BadRequestException("Moderation reason is required when hiding a review");
        }

        review.setHidden(hide);
        review.setModerationReason(hide ? reason : null);
        review.setModeratedBy(moderator);
        review.setModeratedAt(LocalDateTime.now());
        Review saved = reviewRepository.save(review);

        recalculateProductRating(saved.getProduct());
        return ApiResponseDto.ok(
                toAdminReviewDto(saved),
                ServiceMessageConstants.REVIEW_MODERATED,
                HttpStatus.OK.value());
    }

    private void recalculateProductRating(Product product) {
        List<Object[]> rows = reviewRepository.findRatingStatistics(product.getId());
        Object[] statistics = rows.isEmpty() ? new Object[] {0.0, 0L} : rows.get(0);
        double avg = statistics[0] instanceof Number value ? value.doubleValue() : 0.0;
        int count = statistics[1] instanceof Number value ? value.intValue() : 0;
        double roundedAvg = Math.round(avg * 10.0) / 10.0;
        product.setReviewCount(count);
        product.setAverageRating(roundedAvg);
        productRepository.save(product);
    }

    private InventoryAdjustmentDto toInventoryAdjustmentDto(InventoryAdjustment adjustment) {
        return InventoryAdjustmentDto.builder()
                .id(adjustment.getId())
                .productId(adjustment.getProduct().getId())
                .productTitle(adjustment.getProduct().getTitle())
                .sku(adjustment.getProduct().getSku())
                .actorUserId(adjustment.getActor().getId())
                .actorName(adjustment.getActor().getFullName())
                .reasonCode(adjustment.getReasonCode())
                .quantityDelta(adjustment.getQuantityDelta())
                .previousQuantity(adjustment.getPreviousQuantity())
                .newQuantity(adjustment.getNewQuantity())
                .note(adjustment.getNote())
                .createdAt(adjustment.getCreatedAt())
                .build();
    }

    private AdminReviewDto toAdminReviewDto(Review review) {
        return AdminReviewDto.builder()
                .id(review.getId())
                .productId(review.getProduct().getId())
                .productTitle(review.getProduct().getTitle())
                .userId(review.getUser().getId())
                .authorName(review.getUser().getFullName())
                .rating(review.getRating())
                .title(review.getTitle())
                .comment(review.getComment())
                .verifiedPurchase(review.isVerifiedPurchase())
                .hidden(review.isHidden())
                .moderationReason(review.getModerationReason())
                .moderatedAt(review.getModeratedAt())
                .createdAt(review.getCreatedAt())
                .build();
    }
}
