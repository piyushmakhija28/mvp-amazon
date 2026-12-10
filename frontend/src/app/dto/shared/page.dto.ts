/**
 * Pagination metadata included in paginated API responses.
 */
export interface PageMetadata {
  readonly page: number;
  readonly size: number;
  readonly totalElements: number;
  readonly totalPages: number;
  readonly last: boolean;
}

/**
 * Paginated collection wrapper pairing content items with pagination metadata.
 */
export interface PageDto<T> {
  readonly content: readonly T[];
  readonly pagination: PageMetadata;
}
