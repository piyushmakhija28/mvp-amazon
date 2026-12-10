package com.amazon.mvp.service.impl;

import com.amazon.mvp.constants.ServiceMessageConstants;
import com.amazon.mvp.dto.AddressDto;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.entity.Address;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.form.AddressCreateForm;
import com.amazon.mvp.form.AddressUpdateForm;
import com.amazon.mvp.repository.AddressRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.SecurityUtils;
import com.amazon.mvp.service.AddressServices;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.exception.BadRequestException;

/**
 * Service implementation managing customer shipping address book CRUD and default address selection.
 */
@Service
class AddressServicesImpl extends AddressServiceHelper implements AddressServices {

    private final UserRepository userRepository;

    AddressServicesImpl(AddressRepository addressRepository, UserRepository userRepository) {
        super(addressRepository);
        this.userRepository = userRepository;
    }

    @Override
    public ApiResponseDto<List<AddressDto>> listAddresses() {
        User user = SecurityUtils.getCurrentUser();
        List<AddressDto> addresses = addressRepository
                .findByUserIdOrderByDefaultAddressDescCreatedAtDesc(user.getId())
                .stream()
                .map(this::toDto)
                .toList();
        return ApiResponseDto.ok(
                addresses,
                ServiceMessageConstants.ADDRESSES_FETCHED,
                HttpStatus.OK.value());
    }

    @Override
    public ApiResponseDto<AddressDto> getAddressById(Long addressId) {
        User user = SecurityUtils.getCurrentUser();
        Address address = findOwnedAddressOrThrow(addressId, user.getId());
        return ApiResponseDto.ok(
                toDto(address),
                ServiceMessageConstants.ADDRESS_FETCHED,
                HttpStatus.OK.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<AddressDto> createAddress(AddressCreateForm form) {
        User user = lockCurrentUser();
        boolean hasExisting = addressRepository.countByUserId(user.getId()) > 0;
        boolean makeDefault = Boolean.TRUE.equals(form.getIsDefault()) || !hasExisting;

        if (makeDefault && hasExisting) {
            addressRepository.clearDefaultForUser(user.getId());
            user = userRepository.findById(user.getId()).orElseThrow();
        }

        Address address = Address.builder()
                .user(user)
                .fullName(form.getFullName().trim())
                .phone(form.getPhone().trim())
                .line1(form.getLine1().trim())
                .line2(form.getLine2() != null && !form.getLine2().isBlank() ? form.getLine2().trim() : null)
                .landmark(form.getLandmark() != null && !form.getLandmark().isBlank() ? form.getLandmark().trim() : null)
                .city(form.getCity().trim())
                .state(form.getState().trim())
                .postalCode(form.getPostalCode().trim())
                .country(form.getCountry().trim())
                .defaultAddress(makeDefault)
                .defaultUserId(makeDefault ? user.getId() : null)
                .build();

        Address saved = addressRepository.save(address);
        return ApiResponseDto.ok(
                toDto(saved),
                ServiceMessageConstants.ADDRESS_CREATED,
                HttpStatus.CREATED.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<AddressDto> updateAddress(Long addressId, AddressUpdateForm form) {
        User user = lockCurrentUser();
        Address address = findOwnedAddressOrThrow(addressId, user.getId());

        if (form.getFullName() != null && !form.getFullName().isBlank()) {
            address.setFullName(form.getFullName().trim());
        }
        if (form.getPhone() != null && !form.getPhone().isBlank()) {
            address.setPhone(form.getPhone().trim());
        }
        if (form.getLine1() != null && !form.getLine1().isBlank()) {
            address.setLine1(form.getLine1().trim());
        }
        if (form.getLine2() != null) {
            address.setLine2(form.getLine2().isBlank() ? null : form.getLine2().trim());
        }
        if (form.getLandmark() != null) {
            address.setLandmark(form.getLandmark().isBlank() ? null : form.getLandmark().trim());
        }
        if (form.getCity() != null && !form.getCity().isBlank()) {
            address.setCity(form.getCity().trim());
        }
        if (form.getState() != null && !form.getState().isBlank()) {
            address.setState(form.getState().trim());
        }
        if (form.getPostalCode() != null && !form.getPostalCode().isBlank()) {
            address.setPostalCode(form.getPostalCode().trim());
        }
        if (form.getCountry() != null && !form.getCountry().isBlank()) {
            address.setCountry(form.getCountry().trim());
        }
        if (Boolean.TRUE.equals(form.getIsDefault())) {
            addressRepository.clearDefaultForUser(user.getId());
            address = findOwnedAddressOrThrow(addressId, user.getId());
            address.setDefaultAddress(true);
            address.setDefaultUserId(user.getId());
        } else if (Boolean.FALSE.equals(form.getIsDefault())) {
            if (address.isDefaultAddress()
                    && addressRepository.countByUserIdAndDefaultAddressTrue(user.getId()) <= 1) {
                throw new BadRequestException("At least one saved address must remain the default address");
            }
            address.setDefaultAddress(false);
            address.setDefaultUserId(null);
        }

        Address saved = addressRepository.save(address);
        return ApiResponseDto.ok(
                toDto(saved),
                ServiceMessageConstants.ADDRESS_UPDATED,
                HttpStatus.OK.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<Void> deleteAddress(Long addressId) {
        User user = lockCurrentUser();
        Address address = findOwnedAddressOrThrow(addressId, user.getId());
        boolean wasDefault = address.isDefaultAddress();
        addressRepository.delete(address);
        addressRepository.flush();

        if (wasDefault) {
            List<Address> remaining = addressRepository
                    .findByUserIdOrderByDefaultAddressDescCreatedAtDesc(user.getId());
            if (!remaining.isEmpty()) {
                Address nextDefault = remaining.get(0);
                nextDefault.setDefaultAddress(true);
                nextDefault.setDefaultUserId(user.getId());
                addressRepository.save(nextDefault);
            }
        }

        return ApiResponseDto.ok(
                null,
                ServiceMessageConstants.ADDRESS_DELETED,
                HttpStatus.OK.value());
    }

    @Override
    @Transactional
    public ApiResponseDto<AddressDto> setDefaultAddress(Long addressId) {
        User user = lockCurrentUser();
        findOwnedAddressOrThrow(addressId, user.getId());
        addressRepository.clearDefaultForUser(user.getId());
        Address address = findOwnedAddressOrThrow(addressId, user.getId());
        address.setDefaultAddress(true);
        address.setDefaultUserId(user.getId());
        Address saved = addressRepository.save(address);
        return ApiResponseDto.ok(
                toDto(saved),
                ServiceMessageConstants.ADDRESS_DEFAULT_UPDATED,
                HttpStatus.OK.value());
    }

    private User lockCurrentUser() {
        Long userId = SecurityUtils.getCurrentUser().getId();
        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));
    }
}
