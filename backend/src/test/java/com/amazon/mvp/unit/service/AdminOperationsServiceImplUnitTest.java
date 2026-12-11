package com.amazon.mvp.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.amazon.mvp.dto.AdminReviewDto;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.InventoryAdjustmentDto;
import com.amazon.mvp.entity.InventoryAdjustment;
import com.amazon.mvp.entity.Product;
import com.amazon.mvp.entity.Review;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.InventoryAdjustmentReason;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.form.InventoryAdjustmentForm;
import com.amazon.mvp.form.ReviewModerationForm;
import com.amazon.mvp.repository.InventoryAdjustmentRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.repository.ReviewRepository;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.impl.AdminOperationsServiceImpl;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link AdminOperationsServiceImpl}.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AdminOperationsServiceImpl Unit Tests")
class AdminOperationsServiceImplUnitTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private InventoryAdjustmentRepository inventoryAdjustmentRepository;

    @Mock
    private ReviewRepository reviewRepository;

    @InjectMocks
    private AdminOperationsServiceImpl adminOperationsService;

    /**
     * Verifies positive inventory adjustment updates stock and records an immutable ledger entry.
     */
    @Test
    @DisplayName("should adjust inventory and record audit ledger entry")
    void shouldAdjustInventoryAndRecordAuditEntry() {
        User admin = User.builder().id(1L).fullName("Store Admin").role(Role.ADMIN).build();
        Product product = Product.builder()
                .id(10L)
                .title("Studio Headphones")
                .sku("ELC-1001")
                .stockQuantity(12)
                .build();
        InventoryAdjustmentForm form = new InventoryAdjustmentForm();
        form.setReasonCode(InventoryAdjustmentReason.RESTOCK);
        form.setQuantityDelta(8);
        form.setNote("Supplier batch #42");

        when(productRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(product));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
        when(inventoryAdjustmentRepository.save(any(InventoryAdjustment.class))).thenAnswer(inv -> {
            InventoryAdjustment saved = inv.getArgument(0);
            saved.setId(55L);
            return saved;
        });

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::getCurrentUser).thenReturn(admin);

            ApiResponseDto<InventoryAdjustmentDto> response = adminOperationsService.adjustInventory(10L, form);

            assertThat(response.getStatus()).isEqualTo(201);
            assertThat(response.getData().getPreviousQuantity()).isEqualTo(12);
            assertThat(response.getData().getNewQuantity()).isEqualTo(20);
            assertThat(response.getData().getReasonCode()).isEqualTo(InventoryAdjustmentReason.RESTOCK);
            assertThat(product.getStockQuantity()).isEqualTo(20);
            verify(inventoryAdjustmentRepository).save(any(InventoryAdjustment.class));
        }
    }

    /**
     * Verifies stock adjustment rejects negative resulting stock quantities.
     */
    @Test
    @DisplayName("should reject inventory adjustment when stock becomes negative")
    void shouldRejectNegativeInventoryResult() {
        User admin = User.builder().id(1L).fullName("Store Admin").role(Role.ADMIN).build();
        Product product = Product.builder()
                .id(10L)
                .title("Studio Headphones")
                .sku("ELC-1001")
                .stockQuantity(3)
                .build();
        InventoryAdjustmentForm form = new InventoryAdjustmentForm();
        form.setReasonCode(InventoryAdjustmentReason.DAMAGED);
        form.setQuantityDelta(-5);

        when(productRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(product));

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::getCurrentUser).thenReturn(admin);

            assertThatThrownBy(() -> adminOperationsService.adjustInventory(10L, form))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Insufficient stock");
        }
    }

    /**
     * Verifies hiding a review persists moderation metadata and recalculates product rating aggregates.
     */
    @Test
    @DisplayName("should hide review and recalculate product rating aggregates")
    void shouldHideReviewAndRecalculateRating() {
        User admin = User.builder().id(1L).fullName("Store Admin").role(Role.ADMIN).build();
        User author = User.builder().id(2L).fullName("Asha Rao").role(Role.CUSTOMER).build();
        Product product = Product.builder()
                .id(10L)
                .title("Studio Headphones")
                .averageRating(5.0)
                .reviewCount(1)
                .build();
        Review review = Review.builder()
                .id(99L)
                .product(product)
                .user(author)
                .rating(5)
                .title("Great")
                .comment("Works well")
                .hidden(false)
                .build();

        ReviewModerationForm form = new ReviewModerationForm();
        form.setHidden(true);
        form.setModerationReason("Promotional spam link");

        when(reviewRepository.findById(99L)).thenReturn(Optional.of(review));
        when(reviewRepository.save(any(Review.class))).thenAnswer(inv -> inv.getArgument(0));
        when(reviewRepository.findRatingStatistics(10L))
                .thenReturn(Collections.singletonList(new Object[] {0.0, 0L}));
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::getCurrentUser).thenReturn(admin);

            ApiResponseDto<AdminReviewDto> response = adminOperationsService.moderateReview(99L, form);

            assertThat(response.getStatus()).isEqualTo(200);
            assertThat(response.getData().isHidden()).isTrue();
            assertThat(response.getData().getModerationReason()).isEqualTo("Promotional spam link");
            assertThat(product.getReviewCount()).isZero();
            assertThat(product.getAverageRating()).isEqualTo(0.0);
        }
    }

    /**
     * Verifies hiding a review without a moderation reason is rejected.
     */
    @Test
    @DisplayName("should reject hiding review without moderation reason")
    void shouldRejectHideWithoutReason() {
        User admin = User.builder().id(1L).fullName("Store Admin").role(Role.ADMIN).build();
        User author = User.builder().id(2L).fullName("Asha Rao").role(Role.CUSTOMER).build();
        Product product = Product.builder().id(10L).title("Studio Headphones").build();
        Review review = Review.builder().id(99L).product(product).user(author).rating(4).build();

        ReviewModerationForm form = new ReviewModerationForm();
        form.setHidden(true);
        form.setModerationReason("   ");

        when(reviewRepository.findById(99L)).thenReturn(Optional.of(review));

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::getCurrentUser).thenReturn(admin);

            assertThatThrownBy(() -> adminOperationsService.moderateReview(99L, form))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Moderation reason is required");
        }
    }
}
