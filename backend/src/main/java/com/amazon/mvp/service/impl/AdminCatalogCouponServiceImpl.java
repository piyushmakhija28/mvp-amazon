package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CategoryDto;
import com.amazon.mvp.dto.CouponDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.entity.Category;
import com.amazon.mvp.entity.Coupon;
import com.amazon.mvp.enums.DiscountType;
import com.amazon.mvp.exception.BadRequestException;
import com.amazon.mvp.exception.BusinessConflictException;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.CategoryForm;
import com.amazon.mvp.form.CouponForm;
import com.amazon.mvp.repository.CategoryRepository;
import com.amazon.mvp.repository.CouponRepository;
import com.amazon.mvp.repository.ProductRepository;
import com.amazon.mvp.service.AdminCatalogCouponService;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/**
 * Service implementation for administrative category CRUD and promotional coupon management.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminCatalogCouponServiceImpl implements AdminCatalogCouponService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CouponRepository couponRepository;

    @Override
    public ApiResponseDto<List<CategoryDto>> listAllCategories() {
        Map<Long, Long> activeCounts = new HashMap<>();
        productRepository.countActiveProductsByCategory().forEach(row ->
                activeCounts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue()));
        List<CategoryDto> categories = categoryRepository.findAllByOrderByDisplayOrderAscNameAsc().stream()
                .map(cat -> toCategoryDto(cat, activeCounts.getOrDefault(cat.getId(), 0L)))
                .toList();
        return ApiResponseDto.ok(categories, ServiceMessageConstants.ADMIN_CATEGORIES_FETCHED, 200);
    }

    @Override
    public ApiResponseDto<CategoryDto> createCategory(CategoryForm form) {
        String name = form.getName().trim();
        String slug = resolveSlug(form.getSlug(), name);
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new BusinessConflictException("Category with this name already exists");
        }
        if (categoryRepository.existsBySlugIgnoreCase(slug)) {
            throw new BusinessConflictException("Category with this slug already exists");
        }
        Category category = Category.builder()
                .name(name)
                .slug(slug)
                .description(form.getDescription() != null ? form.getDescription().trim() : null)
                .displayOrder(form.getDisplayOrder() != null ? form.getDisplayOrder() : 0)
                .active(form.getActive() == null || form.getActive())
                .build();
        Category saved = categoryRepository.save(category);
        log.info("Created categoryId={} slug={}", saved.getId(), saved.getSlug());
        return ApiResponseDto.ok(toCategoryDto(saved, 0L), ServiceMessageConstants.CATEGORY_CREATED, 201);
    }

    @Override
    public ApiResponseDto<CategoryDto> updateCategory(Long categoryId, CategoryForm form) {
        Category existing = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + categoryId));
        String name = form.getName().trim();
        String slug = resolveSlug(form.getSlug(), name);
        if (!existing.getName().equalsIgnoreCase(name) && categoryRepository.existsByNameIgnoreCase(name)) {
            throw new BusinessConflictException("Category with this name already exists");
        }
        if (!existing.getSlug().equalsIgnoreCase(slug) && categoryRepository.existsBySlugIgnoreCase(slug)) {
            throw new BusinessConflictException("Category with this slug already exists");
        }
        existing.setName(name);
        existing.setSlug(slug);
        if (form.getDescription() != null) {
            existing.setDescription(form.getDescription().trim());
        }
        if (form.getDisplayOrder() != null) {
            existing.setDisplayOrder(form.getDisplayOrder());
        }
        if (form.getActive() != null) {
            existing.setActive(form.getActive());
        }
        Category saved = categoryRepository.save(existing);
        log.info("Updated categoryId={} active={}", saved.getId(), saved.isActive());
        return ApiResponseDto.ok(toCategoryDto(saved, 0L), ServiceMessageConstants.CATEGORY_UPDATED, 200);
    }

    @Override
    public ApiResponseDto<Void> deleteOrArchiveCategory(Long categoryId) {
        Category existing = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + categoryId));
        if (productRepository.existsByCategoryId(categoryId)) {
            existing.setActive(false);
            categoryRepository.save(existing);
            log.info("Archived categoryId={} because products reference it", categoryId);
        } else {
            categoryRepository.delete(existing);
            log.info("Deleted unused categoryId={}", categoryId);
        }
        return ApiResponseDto.ok(null, ServiceMessageConstants.CATEGORY_DELETED, 200);
    }

    @Override
    public ApiResponseDto<PageResponseDto<CouponDto>> listCoupons(int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        Page<CouponDto> coupons = couponRepository
                .findAllByOrderByCreatedAtDescIdDesc(PageRequest.of(safePage, safeSize))
                .map(this::toCouponDto);
        return ApiResponseDto.ok(PageResponseDto.from(coupons), ServiceMessageConstants.COUPONS_FETCHED, 200);
    }

    @Override
    public ApiResponseDto<CouponDto> createCoupon(CouponForm form) {
        validateCouponForm(form);
        String code = form.getCode().trim().toUpperCase(Locale.ROOT);
        if (couponRepository.existsByCodeIgnoreCase(code)) {
            throw new BusinessConflictException("Coupon code already exists: " + code);
        }
        Coupon coupon = Coupon.builder()
                .code(code)
                .description(form.getDescription().trim())
                .discountType(form.getDiscountType())
                .discountValue(form.getDiscountValue())
                .maxDiscountAmount(form.getMaxDiscountAmount())
                .minOrderSubtotal(form.getMinOrderSubtotal() != null ? form.getMinOrderSubtotal() : BigDecimal.ZERO)
                .usageLimit(form.getUsageLimit())
                .validFrom(form.getValidFrom())
                .validUntil(form.getValidUntil())
                .active(form.getActive() == null || form.getActive())
                .build();
        Coupon saved = couponRepository.save(coupon);
        log.info("Created couponId={} code={}", saved.getId(), saved.getCode());
        return ApiResponseDto.ok(toCouponDto(saved), ServiceMessageConstants.COUPON_CREATED, 201);
    }

    @Override
    public ApiResponseDto<CouponDto> updateCoupon(Long couponId, CouponForm form) {
        validateCouponForm(form);
        Coupon existing = couponRepository.findById(couponId)
                .orElseThrow(() -> new ResourceNotFoundException("Coupon not found: " + couponId));
        String code = form.getCode().trim().toUpperCase(Locale.ROOT);
        if (!existing.getCode().equalsIgnoreCase(code) && couponRepository.existsByCodeIgnoreCase(code)) {
            throw new BusinessConflictException("Coupon code already exists: " + code);
        }
        if (form.getUsageLimit() != null && form.getUsageLimit() < existing.getUsedCount()) {
            throw new BusinessConflictException("Usage limit cannot be less than already used count");
        }
        existing.setCode(code);
        existing.setDescription(form.getDescription().trim());
        existing.setDiscountType(form.getDiscountType());
        existing.setDiscountValue(form.getDiscountValue());
        existing.setMaxDiscountAmount(form.getMaxDiscountAmount());
        existing.setMinOrderSubtotal(form.getMinOrderSubtotal() != null ? form.getMinOrderSubtotal() : BigDecimal.ZERO);
        existing.setUsageLimit(form.getUsageLimit());
        existing.setValidFrom(form.getValidFrom());
        existing.setValidUntil(form.getValidUntil());
        if (form.getActive() != null) {
            existing.setActive(form.getActive());
        }
        Coupon saved = couponRepository.save(existing);
        log.info("Updated couponId={} code={}", saved.getId(), saved.getCode());
        return ApiResponseDto.ok(toCouponDto(saved), ServiceMessageConstants.COUPON_UPDATED, 200);
    }

    @Override
    public ApiResponseDto<Void> deactivateCoupon(Long couponId) {
        Coupon existing = couponRepository.findById(couponId)
                .orElseThrow(() -> new ResourceNotFoundException("Coupon not found: " + couponId));
        existing.setActive(false);
        couponRepository.save(existing);
        log.info("Deactivated couponId={} code={}", existing.getId(), existing.getCode());
        return ApiResponseDto.ok(null, ServiceMessageConstants.COUPON_DEACTIVATED, 200);
    }

    private void validateCouponForm(CouponForm form) {
        if (!form.getValidUntil().isAfter(form.getValidFrom())) {
            throw new BadRequestException("Coupon validUntil must be after validFrom");
        }
        if (form.getDiscountType() == DiscountType.PERCENTAGE && form.getDiscountValue().compareTo(ONE_HUNDRED) > 0) {
            throw new BadRequestException("Percentage discount cannot exceed 100");
        }
    }

    private String resolveSlug(String requestedSlug, String name) {
        if (requestedSlug != null && !requestedSlug.isBlank()) {
            return requestedSlug.trim().toLowerCase(Locale.ROOT);
        }
        String generated = name.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (generated.isEmpty()) {
            throw new BadRequestException("Could not derive a valid slug from category name");
        }
        return generated;
    }

    private CategoryDto toCategoryDto(Category category, long productCount) {
        return CategoryDto.builder()
                .id(category.getId())
                .name(category.getName())
                .slug(category.getSlug())
                .description(category.getDescription())
                .active(category.isActive())
                .displayOrder(category.getDisplayOrder())
                .productCount(productCount)
                .build();
    }

    private CouponDto toCouponDto(Coupon coupon) {
        return CouponDto.builder()
                .id(coupon.getId())
                .code(coupon.getCode())
                .description(coupon.getDescription())
                .discountType(coupon.getDiscountType())
                .discountValue(coupon.getDiscountValue())
                .maxDiscountAmount(coupon.getMaxDiscountAmount())
                .minOrderSubtotal(coupon.getMinOrderSubtotal())
                .usageLimit(coupon.getUsageLimit())
                .usedCount(coupon.getUsedCount())
                .validFrom(coupon.getValidFrom())
                .validUntil(coupon.getValidUntil())
                .active(coupon.isActive())
                .createdAt(coupon.getCreatedAt())
                .build();
    }
}
