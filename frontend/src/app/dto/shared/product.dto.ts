/**
 * Catalog category DTO with active product count.
 */
export interface CategoryDto {
  readonly id: number;
  readonly name: string;
  readonly slug: string;
  readonly description?: string;
  readonly active?: boolean;
  readonly displayOrder?: number;
  readonly productCount: number;
}

/**
 * Compact product summary DTO for catalog grids and search results.
 */
export interface ProductSummaryDto {
  readonly id: number;
  readonly sku: string;
  readonly title: string;
  readonly brand?: string;
  readonly price: number;
  readonly mrp: number;
  readonly discountPercent: number;
  readonly averageRating: number;
  readonly reviewCount: number;
  /** Physical on-hand stock, primarily for administrator inventory management. */
  readonly stockQuantity: number;
  /** Sellable units after checkout reservations; use for customer availability. */
  readonly availableStockQuantity: number;
  readonly imageUrl?: string;
  readonly categoryName?: string;
  readonly isPrimeEligible: boolean;
}

/**
 * Full product detail DTO including gallery URLs and category metadata.
 */
export interface ProductDto {
  readonly id: number;
  readonly sku: string;
  readonly title: string;
  readonly brand?: string;
  readonly description: string;
  readonly price: number;
  readonly mrp: number;
  readonly discountPercent: number;
  readonly averageRating: number;
  readonly reviewCount: number;
  readonly gstRatePercent: number;
  readonly hsnCode?: string;
  readonly ratingHistogram: Readonly<Record<number, number>>;
  /** Physical on-hand stock, primarily for administrator inventory management. */
  readonly stockQuantity: number;
  /** Sellable units after checkout reservations; use for customer availability. */
  readonly availableStockQuantity: number;
  readonly imageUrl?: string;
  readonly galleryUrls?: readonly string[];
  readonly category?: CategoryDto;
  readonly isPrimeEligible: boolean;
  readonly active: boolean;
  readonly createdAt: string;
}

/**
 * Supported sort keys for catalog product queries.
 */
export type ProductSortBy = 'relevance' | 'price_asc' | 'price_desc' | 'rating_desc' | 'newest';

/**
 * Query parameters for searching, filtering, sorting, and paginating products.
 */
export interface ProductFilterParams {
  readonly q?: string;
  readonly categoryId?: number;
  readonly minPrice?: number;
  readonly maxPrice?: number;
  readonly minRating?: number;
  /** Minimum calculated discount percentage, 0..100. */
  readonly minDiscountPercent?: number;
  readonly brand?: string;
  readonly inStockOnly?: boolean;
  readonly sortBy?: ProductSortBy;
  readonly page?: number;
  readonly size?: number;
}

/**
 * Customer product review DTO.
 */
export interface ReviewDto {
  readonly id: number;
  readonly productId: number;
  readonly userId: number;
  readonly authorName: string;
  readonly rating: number;
  readonly title: string;
  readonly comment: string;
  readonly verifiedPurchase: boolean;
  readonly createdAt: string;
}
