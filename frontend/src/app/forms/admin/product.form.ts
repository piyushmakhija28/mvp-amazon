/**
 * Inbound form payload for creating a new product as an administrator.
 */
export interface ProductCreateForm {
  readonly sku: string;
  readonly title: string;
  readonly brand?: string;
  readonly description: string;
  readonly price: number;
  readonly mrp: number;
  readonly gstRatePercent: number;
  readonly hsnCode?: string;
  readonly stockQuantity: number;
  readonly categoryId: number;
  readonly imageUrl?: string;
  readonly galleryUrls?: readonly string[];
  readonly isPrimeEligible?: boolean;
}

/**
 * Inbound form payload for updating an existing product as an administrator.
 */
export interface ProductUpdateForm {
  readonly title?: string;
  readonly brand?: string;
  readonly description?: string;
  readonly price?: number;
  readonly mrp?: number;
  readonly gstRatePercent?: number;
  readonly hsnCode?: string;
  readonly stockQuantity?: number;
  readonly categoryId?: number;
  readonly imageUrl?: string;
  readonly galleryUrls?: readonly string[];
  readonly isPrimeEligible?: boolean;
  readonly active?: boolean;
}
