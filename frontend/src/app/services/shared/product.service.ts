import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import type {
  CategoryDto,
  PageDto,
  ProductDto,
  ProductFilterParams,
  ProductSummaryDto,
  ReviewDto
} from '../../dto/shared';
import type { ReviewCreateForm, ReviewUpdateForm } from '../../forms/shared/review.form';
import { ApiClientService } from './api-client.service';

/**
 * Provides catalog browsing, search/filter/sort queries, categories, and product reviews.
 */
@Injectable({ providedIn: 'root' })
export class ProductService {
  private readonly api = inject(ApiClientService);

  /**
   * Searches, filters, sorts, and paginates active catalog products.
   *
   * @param filters - Optional search query, category, price, rating, stock, sort, and page options
   * @returns Observable emitting paginated product summaries
   */
  listProducts(filters: ProductFilterParams = {}): Observable<PageDto<ProductSummaryDto>> {
    return this.api.get<PageDto<ProductSummaryDto>>('/products', {
      q: filters.q,
      categoryId: filters.categoryId,
      minPrice: filters.minPrice,
      maxPrice: filters.maxPrice,
      minRating: filters.minRating,
      minDiscountPercent: filters.minDiscountPercent,
      brand: filters.brand,
      inStockOnly: filters.inStockOnly,
      sortBy: filters.sortBy,
      page: filters.page,
      size: filters.size
    });
  }

  /**
   * Returns up to five product suggestions for the search autocomplete.
   *
   * @param query - Search text entered by the customer
   * @returns Observable emitting matching product summaries
   */
  suggestProducts(query: string): Observable<readonly ProductSummaryDto[]> {
    return this.api.get<readonly ProductSummaryDto[]>('/products/suggest', { q: query });
  }

  /**
   * Retrieves full product details by identifier.
   *
   * @param productId - Unique product identifier
   * @returns Observable emitting the full product DTO
   */
  getProductById(productId: number): Observable<ProductDto> {
    return this.api.get<ProductDto>(`/products/${productId}`);
  }

  relatedProducts(productId: number): Observable<readonly ProductSummaryDto[]> {
    return this.api.get<readonly ProductSummaryDto[]>(`/products/${productId}/related`);
  }

  /**
   * Lists all active catalog categories with product counts.
   *
   * @returns Observable emitting category DTOs
   */
  listCategories(): Observable<readonly CategoryDto[]> {
    return this.api.get<readonly CategoryDto[]>('/products/categories');
  }

  /**
   * Lists paginated customer reviews for a product.
   *
   * @param productId - Unique product identifier
   * @param page - Zero-based page index
   * @param size - Page size
   * @returns Observable emitting paginated reviews
   */
  listReviews(productId: number, page = 0, size = 10): Observable<PageDto<ReviewDto>> {
    return this.api.get<PageDto<ReviewDto>>(`/products/${productId}/reviews`, { page, size });
  }

  /**
   * Submits a new customer review for a product.
   *
   * @param productId - Unique product identifier
   * @param form - Review rating, title, and comment
   * @returns Observable emitting the created review DTO
   */
  createReview(productId: number, form: ReviewCreateForm): Observable<ReviewDto> {
    return this.api.post<ReviewDto, ReviewCreateForm>(`/products/${productId}/reviews`, form);
  }

  /**
   * Updates an existing customer review.
   *
   * @param reviewId - Unique review identifier
   * @param form - Updated review fields
   * @returns Observable emitting the updated review DTO
   */
  updateReview(reviewId: number, form: ReviewUpdateForm): Observable<ReviewDto> {
    return this.api.put<ReviewDto, ReviewUpdateForm>(`/reviews/${reviewId}`, form);
  }

  /**
   * Deletes an existing customer review.
   *
   * @param reviewId - Unique review identifier
   * @returns Observable completing when deleted
   */
  deleteReview(reviewId: number): Observable<void> {
    return this.api.delete<void>(`/reviews/${reviewId}`);
  }
}
