package com.amazon.mvp.service.impl;

import com.amazon.mvp.dto.AddressDto;
import com.amazon.mvp.entity.Address;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.repository.AddressRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

/**
 * Abstract helper providing shared address lookups and DTO mapping for AddressServicesImpl.
 */
@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
abstract class AddressServiceHelper {

    protected final AddressRepository addressRepository;

    /**
     * Maps an Address entity into an outbound AddressDto.
     *
     * @param address address entity
     * @return mapped AddressDto
     */
    protected AddressDto toDto(Address address) {
        return AddressDto.builder()
                .id(address.getId())
                .fullName(address.getFullName())
                .phone(address.getPhone())
                .line1(address.getLine1())
                .line2(address.getLine2())
                .landmark(address.getLandmark())
                .city(address.getCity())
                .state(address.getState())
                .postalCode(address.getPostalCode())
                .country(address.getCountry())
                .isDefault(address.isDefaultAddress())
                .build();
    }

    /**
     * Finds a saved address owned by the given user or throws ResourceNotFoundException.
     *
     * @param addressId address identifier
     * @param userId    owner user identifier
     * @return resolved Address entity
     */
    protected Address findOwnedAddressOrThrow(Long addressId, Long userId) {
        return addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address not found: " + addressId));
    }
}
