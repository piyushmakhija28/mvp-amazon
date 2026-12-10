/**
 * Inbound form payload for creating a new shipping address.
 */
export interface AddressCreateForm {
  readonly fullName: string;
  readonly phone: string;
  readonly line1: string;
  readonly line2?: string;
  readonly landmark?: string;
  readonly city: string;
  readonly state: string;
  readonly postalCode: string;
  readonly country: string;
  readonly isDefault?: boolean;
}

/**
 * Inbound form payload for updating an existing shipping address.
 */
export interface AddressUpdateForm {
  readonly fullName?: string;
  readonly phone?: string;
  readonly line1?: string;
  readonly line2?: string;
  readonly landmark?: string;
  readonly city?: string;
  readonly state?: string;
  readonly postalCode?: string;
  readonly country?: string;
  readonly isDefault?: boolean;
}
