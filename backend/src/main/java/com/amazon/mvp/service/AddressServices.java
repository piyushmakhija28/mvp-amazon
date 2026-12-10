package com.amazon.mvp.service;

import com.amazon.mvp.dto.AddressDto;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.form.AddressCreateForm;
import com.amazon.mvp.form.AddressUpdateForm;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service contract managing customer shipping address book CRUD and default address selection.
 */
public interface AddressServices {

    /**
     * Lists all saved shipping addresses for the currently authenticated user.
     *
     * @return wrapped list of AddressDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<List<AddressDto>> listAddresses();

    /**
     * Retrieves a single saved address owned by the currently authenticated user.
     *
     * @param addressId address identifier
     * @return wrapped AddressDto
     */
    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    ApiResponseDto<AddressDto> getAddressById(Long addressId);

    /**
     * Creates a new shipping address for the authenticated user.
     *
     * @param form validated address creation payload
     * @return wrapped created AddressDto with HTTP 201
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<AddressDto> createAddress(AddressCreateForm form);

    /**
     * Updates an existing shipping address owned by the authenticated user.
     *
     * @param addressId address identifier
     * @param form      validated address update payload
     * @return wrapped updated AddressDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<AddressDto> updateAddress(Long addressId, AddressUpdateForm form);

    /**
     * Deletes a saved address owned by the authenticated user.
     *
     * @param addressId address identifier
     * @return wrapped empty ApiResponseDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<Void> deleteAddress(Long addressId);

    /**
     * Marks a saved address as the default shipping address for the authenticated user.
     *
     * @param addressId address identifier
     * @return wrapped updated AddressDto
     */
    @Transactional(rollbackFor = DataAccessException.class, propagation = Propagation.REQUIRES_NEW)
    ApiResponseDto<AddressDto> setDefaultAddress(Long addressId);
}
