package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.lenient;

import com.amazon.mvp.dto.AddressDto;
import com.amazon.mvp.dto.ApiResponseDto;
import com.amazon.mvp.entity.Address;
import com.amazon.mvp.entity.User;
import com.amazon.mvp.enums.Role;
import com.amazon.mvp.exception.ResourceNotFoundException;
import com.amazon.mvp.form.AddressCreateForm;
import com.amazon.mvp.form.AddressUpdateForm;
import com.amazon.mvp.repository.AddressRepository;
import com.amazon.mvp.repository.UserRepository;
import com.amazon.mvp.security.CustomUserDetails;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Triad unit tests for {@link AddressServicesImpl} covering address CRUD and default address promotion.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AddressServicesImpl Unit Tests")
class AddressServicesImplUnitTest {

    @Mock
    private AddressRepository addressRepository;

    @Mock
    private UserRepository userRepository;

    private AddressServicesImpl addressService;
    private User customer;

    /**
     * Initializes the address service and authenticated customer context before each test.
     */
    @BeforeEach
    void setUp() {
        addressService = new AddressServicesImpl(addressRepository, userRepository);
        customer = User.builder().id(1L).fullName("Vikram").email("vikram@example.com").role(Role.CUSTOMER).enabled(true).build();
        lenient().when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(customer));
        lenient().when(userRepository.findById(1L)).thenReturn(Optional.of(customer));

        CustomUserDetails details = new CustomUserDetails(customer);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));
    }

    /**
     * Clears the Spring Security context after each test.
     */
    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Verifies the first address created for a user is automatically marked as default.
     */
    @Test
    @DisplayName("should mark first created address as default automatically")
    void shouldMarkFirstAddressAsDefault() {
        AddressCreateForm form = new AddressCreateForm();
        form.setFullName("Vikram");
        form.setPhone("9876543210");
        form.setLine1("42 MG Road");
        form.setCity("Bengaluru");
        form.setState("Karnataka");
        form.setPostalCode("560001");
        form.setCountry("India");
        form.setIsDefault(false);

        Address saved = Address.builder()
                .id(10L)
                .user(customer)
                .fullName("Vikram")
                .phone("9876543210")
                .line1("42 MG Road")
                .city("Bengaluru")
                .state("Karnataka")
                .postalCode("560001")
                .country("India")
                .defaultAddress(true)
                .build();

        given(addressRepository.countByUserId(1L)).willReturn(0L);
        given(addressRepository.save(any(Address.class))).willReturn(saved);

        ApiResponseDto<AddressDto> response = addressService.createAddress(form);

        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getData().isDefault()).isTrue();
    }

    /**
     * Verifies creating a new default address clears existing defaults first.
     */
    @Test
    @DisplayName("should clear previous default when creating a new default address")
    void shouldClearPreviousDefaultOnNewDefaultAddress() {
        AddressCreateForm form = new AddressCreateForm();
        form.setFullName("Vikram");
        form.setPhone("9876543210");
        form.setLine1("100 Indiranagar");
        form.setCity("Bengaluru");
        form.setState("Karnataka");
        form.setPostalCode("560038");
        form.setCountry("India");
        form.setIsDefault(true);

        Address saved = Address.builder().id(11L).user(customer).defaultAddress(true).build();
        given(addressRepository.countByUserId(1L)).willReturn(1L);
        given(addressRepository.save(any(Address.class))).willReturn(saved);

        ApiResponseDto<AddressDto> response = addressService.createAddress(form);

        assertThat(response.getStatus()).isEqualTo(201);
        then(addressRepository).should().clearDefaultForUser(1L);
    }

    /**
     * Verifies accessing an unowned or missing address throws ResourceNotFoundException.
     */
    @Test
    @DisplayName("should throw ResourceNotFoundException when address is not owned by user")
    void shouldThrowNotFoundForUnownedAddress() {
        given(addressRepository.findByIdAndUserId(99L, 1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> addressService.getAddressById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    /**
     * Verifies deleting the default address promotes the next remaining address to default.
     */
    @Test
    @DisplayName("should promote next remaining address to default when default address is deleted")
    void shouldPromoteNextAddressWhenDefaultDeleted() {
        Address defaultAddr = Address.builder().id(10L).user(customer).defaultAddress(true).build();
        Address nextAddr = Address.builder().id(11L).user(customer).defaultAddress(false).build();

        given(addressRepository.findByIdAndUserId(10L, 1L)).willReturn(Optional.of(defaultAddr));
        given(addressRepository.findByUserIdOrderByDefaultAddressDescCreatedAtDesc(1L)).willReturn(List.of(nextAddr));

        ApiResponseDto<Void> response = addressService.deleteAddress(10L);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(nextAddr.isDefaultAddress()).isTrue();
        then(addressRepository).should().delete(defaultAddr);
        then(addressRepository).should().save(nextAddr);
    }

    /**
     * Verifies updateAddress updates fields and toggles default flag properly.
     */
    @Test
    @DisplayName("should update address fields and promote to default when requested")
    void shouldUpdateAddressFields() {
        Address existing = Address.builder()
                .id(10L)
                .user(customer)
                .fullName("Old Name")
                .city("Old City")
                .defaultAddress(false)
                .build();

        AddressUpdateForm form = new AddressUpdateForm();
        form.setFullName("New Name");
        form.setCity("Mumbai");
        form.setIsDefault(true);

        given(addressRepository.findByIdAndUserId(10L, 1L)).willReturn(Optional.of(existing));
        given(addressRepository.save(existing)).willReturn(existing);

        ApiResponseDto<AddressDto> response = addressService.updateAddress(10L, form);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getData().getFullName()).isEqualTo("New Name");
        assertThat(response.getData().getCity()).isEqualTo("Mumbai");
        assertThat(response.getData().isDefault()).isTrue();
        then(addressRepository).should().clearDefaultForUser(1L);
    }
}
