package com.amazon.mvp.controller;

import com.amazon.mvp.service.AddressServices;

import com.amazon.mvp.dto.AddressDto;
import com.amazon.mvp.form.AddressCreateForm;
import com.amazon.mvp.form.AddressUpdateForm;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.validation.ValidationSequence;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller exposing customer shipping address book endpoints.
 */
@RestController
@RequestMapping("/api/v1/addresses")
@RequiredArgsConstructor
@Tag(name = "Addresses", description = "Customer shipping and billing address book")
public class AddressController {

    private final AddressServices AddressServices;

    /**
     * Lists all saved addresses for the authenticated user.
     *
     * @return wrapped list of AddressDto
     */
    @GetMapping
    @Operation(summary = "List saved addresses")
    public ResponseEntity<ApiResponseDto<List<AddressDto>>> listAddresses() {
        ApiResponseDto<List<AddressDto>> response = AddressServices.listAddresses();
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Creates a new shipping address for the authenticated user.
     *
     * @param form validated address creation payload
     * @return wrapped created AddressDto with HTTP 201
     */
    @PostMapping
    @Operation(summary = "Create a new address")
    public ResponseEntity<ApiResponseDto<AddressDto>> createAddress(
            @RequestBody @Validated(ValidationSequence.class) AddressCreateForm form) {
        ApiResponseDto<AddressDto> response = AddressServices.createAddress(form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Retrieves a single saved address by identifier.
     *
     * @param addressId address identifier
     * @return wrapped AddressDto
     */
    @GetMapping("/{addressId}")
    @Operation(summary = "Get address by ID")
    public ResponseEntity<ApiResponseDto<AddressDto>> getAddressById(@PathVariable Long addressId) {
        ApiResponseDto<AddressDto> response = AddressServices.getAddressById(addressId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Updates an existing saved address.
     *
     * @param addressId address identifier
     * @param form      validated address update payload
     * @return wrapped updated AddressDto
     */
    @PutMapping("/{addressId}")
    @Operation(summary = "Update an address")
    public ResponseEntity<ApiResponseDto<AddressDto>> updateAddress(
            @PathVariable Long addressId,
            @RequestBody @Validated(ValidationSequence.class) AddressUpdateForm form) {
        ApiResponseDto<AddressDto> response = AddressServices.updateAddress(addressId, form);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Deletes a saved address.
     *
     * @param addressId address identifier
     * @return wrapped empty ApiResponseDto
     */
    @DeleteMapping("/{addressId}")
    @Operation(summary = "Delete an address")
    public ResponseEntity<ApiResponseDto<Void>> deleteAddress(@PathVariable Long addressId) {
        ApiResponseDto<Void> response = AddressServices.deleteAddress(addressId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }

    /**
     * Marks a saved address as the default shipping address.
     *
     * @param addressId address identifier
     * @return wrapped updated AddressDto
     */
    @PatchMapping("/{addressId}/default")
    @Operation(summary = "Set default shipping address")
    public ResponseEntity<ApiResponseDto<AddressDto>> setDefaultAddress(@PathVariable Long addressId) {
        ApiResponseDto<AddressDto> response = AddressServices.setDefaultAddress(addressId);
        return ResponseEntity.status(HttpStatus.valueOf(response.getStatus())).body(response);
    }
}
