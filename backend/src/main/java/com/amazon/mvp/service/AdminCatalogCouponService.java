package com.amazon.mvp.service;

import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.dto.CategoryDto;
import com.amazon.mvp.dto.CouponDto;
import com.amazon.mvp.dto.PageResponseDto;
import com.amazon.mvp.form.CategoryForm;
import com.amazon.mvp.form.CouponForm;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service contract for administrative category CRUD and promotional coupon lifecycle management.
 */
public interface AdminCatalogCouponService {

    /**
     * Lists all categories (active and archived) ordered by display order and name.
     *
     * @return wrapped list of CategoryDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<List<CategoryDto>> listAllCategories();

    /**
     * Creates a new catalog category with unique name and URL slug.
     *
     * @param form validated category payload
     * @return wrapped CategoryDto with HTTP 201
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<CategoryDto> createCategory(CategoryForm form);

    /**
     * Updates an existing catalog category's metadata, ordering, or active state.
     *
     * @param categoryId category identifier
     * @param form       validated category payload
     * @return wrapped updated CategoryDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<CategoryDto> updateCategory(Long categoryId, CategoryForm form);

    /**
     * Archives a category that has linked products, or deletes it if unused.
     *
     * @param categoryId category identifier
     * @return wrapped empty confirmation
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<Void> deleteOrArchiveCategory(Long categoryId);

    /**
     * Lists paginated promotional coupons ordered newest first.
     *
     * @param page zero-based page index
     * @param size page size
     * @return wrapped PageResponseDto of CouponDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<PageResponseDto<CouponDto>> listCoupons(int page, int size);

    /**
     * Creates a new promotional coupon with validated discount rules and date window.
     *
     * @param form validated coupon payload
     * @return wrapped CouponDto with HTTP 201
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<CouponDto> createCoupon(CouponForm form);

    /**
     * Updates an existing promotional coupon's rules, dates, or active state.
     *
     * @param couponId coupon identifier
     * @param form     validated coupon payload
     * @return wrapped updated CouponDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<CouponDto> updateCoupon(Long couponId, CouponForm form);

    /**
     * Deactivates a promotional coupon so it can no longer be redeemed.
     *
     * @param couponId coupon identifier
     * @return wrapped empty confirmation
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<Void> deactivateCoupon(Long couponId);
}
