/**
 * Standard API response envelope returned by all JSON endpoints.
 */
export interface ApiResponseDto<T> {
  readonly data?: T;
  readonly message: string;
  readonly success: boolean;
  readonly status: number;
  readonly timestamp: string;
}
