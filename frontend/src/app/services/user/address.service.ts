import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import type { AddressDto } from '../../dto/shared';
import type { AddressCreateForm, AddressUpdateForm } from '../../forms/user/address.form';
import { ApiClientService } from '../shared/api-client.service';

/**
 * Manages customer shipping and billing addresses.
 */
@Injectable({ providedIn: 'root' })
export class AddressService {
  private readonly api = inject(ApiClientService);

  /**
   * Lists all saved shipping addresses for the authenticated user.
   *
   * @returns Observable emitting the saved addresses
   */
  listAddresses(): Observable<readonly AddressDto[]> {
    return this.api.get<readonly AddressDto[]>('/addresses');
  }

  /**
   * Creates a new shipping address for the authenticated user.
   *
   * @param form - New address payload
   * @returns Observable emitting the created address DTO
   */
  createAddress(form: AddressCreateForm): Observable<AddressDto> {
    return this.api.post<AddressDto, AddressCreateForm>('/addresses', form);
  }

  /**
   * Updates an existing shipping address.
   *
   * @param addressId - Address identifier
   * @param form - Updated address fields
   * @returns Observable emitting the updated address DTO
   */
  updateAddress(addressId: number, form: AddressUpdateForm): Observable<AddressDto> {
    return this.api.put<AddressDto, AddressUpdateForm>(`/addresses/${addressId}`, form);
  }

  /**
   * Deletes a saved shipping address.
   *
   * @param addressId - Address identifier
   * @returns Observable completing when deleted
   */
  deleteAddress(addressId: number): Observable<void> {
    return this.api.delete<void>(`/addresses/${addressId}`);
  }

  /**
   * Marks the specified address as the default shipping address.
   *
   * @param addressId - Address identifier
   * @returns Observable emitting the updated default address DTO
   */
  setDefaultAddress(addressId: number): Observable<AddressDto> {
    return this.api.patch<AddressDto>(`/addresses/${addressId}/default`);
  }
}
