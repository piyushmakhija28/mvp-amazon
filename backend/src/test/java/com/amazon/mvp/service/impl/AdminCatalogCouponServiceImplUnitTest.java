package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CategoryDto;
import com.amazon.mvp.dto.CouponDto;
import com.amazon.mvp.entity.Category;
import com.amazon.mvp.entity.Coupon;
import com.amazon.mvp.enums.DiscountType;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.form.CategoryForm;
import com.amazon.mvp.form.CouponForm;
import com.amazon.mvp.repository.CategoryRepository;
import com.amazon.mvp.repository.CouponRepository;
import com.amazon.mvp.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link AdminCatalogCouponServiceImpl}.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AdminCatalogCouponServiceImpl Unit Tests")
class AdminCatalogCouponServiceImplUnitTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CouponRepository couponRepository;

    private AdminCatalogCouponServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AdminCatalogCouponServiceImpl(categoryRepository, productRepository, couponRepository);
    }

    /**
     * Verifies creating a category auto-derives a slug and returns HTTP 201.
     */
    @Test
    @DisplayName("should create category with derived slug and return 201")
    void shouldCreateCategory() {
        CategoryForm form = new CategoryForm();
        form.setName("Smart Home");
        form.setDescription("Connected home devices");
        form.setDisplayOrder(5);

        given(categoryRepository.existsByNameIgnoreCase("Smart Home")).willReturn(false);
        given(categoryRepository.existsBySlugIgnoreCase("smart-home")).willReturn(false);
        given(categoryRepository.save(any(Category.class))).willAnswer(inv -> {
            Category c = inv.getArgument(0);
            c.setId(99L);
            return c;
        });

        ApiResponseDto<CategoryDto> response = service.createCategory(form);

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getData().getSlug()).isEqualTo("smart-home");
        assertThat(response.getData().isActive()).isTrue();
    }

    /**
     * Verifies deleting a category that still has products archives it instead of hard-deleting.
     */
    @Test
    @DisplayName("should archive category when products reference it")
    void shouldArchiveCategoryWithProducts() {
        Category category = Category.builder().id(10L).name("Audio").slug("audio").active(true).build();
        given(categoryRepository.findById(10L)).willReturn(Optional.of(category));
        given(productRepository.existsByCategoryId(10L)).willReturn(true);

        ApiResponseDto<Void> response = service.deleteOrArchiveCategory(10L);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(category.isActive()).isFalse();
        then(categoryRepository).should().save(category);
        then(categoryRepository).should(never()).delete(any());
    }

    /**
     * Verifies duplicate category names throw BusinessConflictException.
     */
    @Test
    @DisplayName("should reject duplicate category name")
    void shouldRejectDuplicateCategoryName() {
        CategoryForm form = new CategoryForm();
        form.setName("Electronics");
        given(categoryRepository.existsByNameIgnoreCase("Electronics")).willReturn(true);

        assertThatThrownBy(() -> service.createCategory(form))
                .isInstanceOf(BusinessConflictException.class);
    }

    /**
     * Verifies creating a coupon uppercases the code and returns HTTP 201.
     */
    @Test
    @DisplayName("should create percentage coupon and uppercase code")
    void shouldCreateCoupon() {
        CouponForm form = new CouponForm();
        form.setCode("save15");
        form.setDescription("15% off");
        form.setDiscountType(DiscountType.PERCENTAGE);
        form.setDiscountValue(new BigDecimal("15.00"));
        form.setMaxDiscountAmount(new BigDecimal("500.00"));
        form.setValidFrom(LocalDateTime.now().minusDays(1));
        form.setValidUntil(LocalDateTime.now().plusDays(10));

        given(couponRepository.existsByCodeIgnoreCase("SAVE15")).willReturn(false);
        given(couponRepository.save(any(Coupon.class))).willAnswer(inv -> {
            Coupon c = inv.getArgument(0);
            c.setId(5L);
            return c;
        });

        ApiResponseDto<CouponDto> response = service.createCoupon(form);

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getData().getCode()).isEqualTo("SAVE15");
    }

    /**
     * Verifies percentage discounts above 100% are rejected.
     */
    @Test
    @DisplayName("should reject percentage coupon over 100")
    void shouldRejectOver100PercentCoupon() {
        CouponForm form = new CouponForm();
        form.setCode("BAD150");
        form.setDescription("Invalid");
        form.setDiscountType(DiscountType.PERCENTAGE);
        form.setDiscountValue(new BigDecimal("150.00"));
        form.setValidFrom(LocalDateTime.now());
        form.setValidUntil(LocalDateTime.now().plusDays(1));

        assertThatThrownBy(() -> service.createCoupon(form))
                .isInstanceOf(BadRequestException.class);
    }
}
