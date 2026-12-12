import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { CurrencyPipe } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import type {
  CategoryDto,
  PageMetadata,
  ProductFilterParams,
  ProductSortBy,
  ProductSummaryDto
} from '../../../dto/shared';
import { ProductService } from '../../../services/shared/product.service';
import { ToastService } from '../../../services/shared/toast.service';
import { AuthService } from '../../../services/user/auth.service';
import { CartService } from '../../../services/user/cart.service';
import { GuestCartService } from '../../../services/user/guest-cart.service';
import { WishlistService } from '../../../services/user/wishlist.service';
import { ProductCardComponent } from '../product-card/product-card.component';
import { IconComponent } from '../../shared/icon/icon.component';
import { catchError, forkJoin, map, of } from 'rxjs';

/**
 * Storefront landing and catalog page featuring hero banner, category chips, filters, sorting, and pagination.
 */
@Component({
  selector: 'app-home',
  standalone: true,
  imports: [FormsModule, RouterLink, ProductCardComponent, CurrencyPipe, IconComponent],
  templateUrl: './home.component.html',
  styleUrl: './home.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class HomeComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  private readonly router = inject(Router);
  private readonly productService = inject(ProductService);
  private readonly cartService = inject(CartService);
  private readonly guestCartService = inject(GuestCartService);
  private readonly wishlistService = inject(WishlistService);
  private readonly authService = inject(AuthService);
  private readonly toastService = inject(ToastService);

  protected readonly products = signal<readonly ProductSummaryDto[]>([]);
  protected readonly categories = signal<readonly CategoryDto[]>([]);
  protected readonly categoryTiles = signal<readonly CategoryTile[]>([]);
  protected readonly categoriesLoading = signal<boolean>(true);
  protected readonly categoryError = signal<string | null>(null);
  protected readonly pagination = signal<PageMetadata | null>(null);
  protected readonly loading = signal<boolean>(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly mobileFiltersOpen = signal(false);
  private readonly failedHeroImageUrls = signal<ReadonlySet<string>>(new Set());
  protected readonly skeletonCards: readonly number[] = [1, 2, 3, 4, 5, 6];
  protected readonly priceSliderMin = 0;
  protected readonly priceSliderMax = 100000;
  protected readonly priceSliderStep = 500;
  protected readonly priceRangePresets = [
    { label: 'Any price', min: undefined, max: undefined },
    { label: 'Under ₹1,000', min: undefined, max: 999.99 },
    { label: '₹1,000 to under ₹5,000', min: 1000, max: 4999.99 },
    { label: '₹5,000 and above', min: 5000, max: undefined }
  ] as const;
  protected readonly ratingFilterOptions = [4, 3] as const;
  protected readonly discountFilterOptions = [10, 25, 50] as const;

  protected searchQuery = '';
  protected selectedCategoryId?: number;
  protected minPrice?: number;
  protected maxPrice?: number;
  protected minRating?: number;
  protected minDiscountPercent?: number;
  protected inStockOnly = false;
  protected priceSliderSelection = 100000;
  protected sortBy: ProductSortBy = 'relevance';
  protected currentPage = 0;
  protected readonly addingToCartIds = signal<ReadonlySet<number>>(new Set());
  private productRequestId = 0;

  /**
   * Loads catalog categories and subscribes to route query parameters to refresh products.
   */
  ngOnInit(): void {
    this.loadCategories();

    let previousRouteQuery = '';
    let previousCategoryId: number | undefined;
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const nextQuery = (params.get('q') ?? '').trim();
      const catParam = params.get('categoryId');
      const parsedCategoryId = catParam ? Number(catParam) : undefined;
      const nextCategoryId = parsedCategoryId && Number.isSafeInteger(parsedCategoryId) && parsedCategoryId > 0
        ? parsedCategoryId
        : undefined;
      if (nextQuery !== previousRouteQuery || nextCategoryId !== previousCategoryId) {
        this.minPrice = undefined;
        this.maxPrice = undefined;
        this.minRating = undefined;
        this.minDiscountPercent = undefined;
        this.inStockOnly = false;
        this.sortBy = 'relevance';
        this.priceSliderSelection = 100000;
      }
      this.searchQuery = nextQuery;
      this.selectedCategoryId = nextCategoryId;
      previousRouteQuery = nextQuery;
      previousCategoryId = nextCategoryId;
      this.currentPage = 0;
      this.loadProducts();
    });
  }

  /**
   * Fetches products from the API using the active filter, sort, and pagination state.
   */
  protected loadProducts(): void {
    const requestId = ++this.productRequestId;
    this.loading.set(true);
    this.errorMessage.set(null);
    this.pagination.set(null);
    const filters: ProductFilterParams = {
      q: this.searchQuery.trim() || undefined,
      categoryId: this.selectedCategoryId,
      minPrice: this.minPrice,
      maxPrice: this.maxPrice,
      minRating: this.minRating,
      minDiscountPercent: this.minDiscountPercent,
      inStockOnly: this.inStockOnly || undefined,
      sortBy: this.sortBy,
      page: this.currentPage,
      size: 12
    };

    this.productService.listProducts(filters).subscribe({
      next: (page) => {
        if (requestId !== this.productRequestId) return;
        this.products.set(page.content);
        this.pagination.set(page.pagination);
        this.loading.set(false);
      },
      error: (err: Error) => {
        if (requestId !== this.productRequestId) return;
        this.loading.set(false);
        this.products.set([]);
        this.pagination.set(null);
        this.errorMessage.set(err.message || 'Please check your connection and try again.');
      }
    });
  }

  protected loadCategories(): void {
    this.categoriesLoading.set(true);
    this.categoryError.set(null);
    this.productService.listCategories().subscribe({
      next: (cats) => {
        this.categories.set(cats);
        this.categoriesLoading.set(false);
        if (!cats.length) { this.categoryTiles.set([]); return; }
        forkJoin(cats.map((category) => this.productService.listProducts({ categoryId: category.id, page: 0, size: 1 }).pipe(
          map((page) => ({ category, imageUrl: page.content[0]?.imageUrl })),
          catchError(() => of({ category }))
        ))).pipe(takeUntilDestroyed(this.destroyRef)).subscribe((tiles) => this.categoryTiles.set(tiles));
      },
      error: (err: Error) => {
        this.categories.set([]);
        this.categoriesLoading.set(false);
        this.categoryError.set(err.message || 'Categories could not be loaded.');
      }
    });
  }

  /** Uses only currently loaded catalog items as the storefront hero artwork. */
  protected heroProducts(): readonly ProductSummaryDto[] {
    return this.products().filter((product) => Boolean(product.imageUrl && !this.failedHeroImageUrls().has(product.imageUrl))).slice(0, 3);
  }

  protected handleHeroImageError(url: string | null | undefined): void {
    if (url) this.failedHeroImageUrls.update((failed) => new Set(failed).add(url));
  }

  protected isAddingToCart(productId: number): boolean {
    return this.addingToCartIds().has(productId);
  }

  protected toggleMobileFilters(): void {
    this.mobileFiltersOpen.update((open) => !open);
  }

  protected activeFilterCount(): number {
    return Number(this.selectedCategoryId !== undefined) + Number(this.minPrice !== undefined || this.maxPrice !== undefined)
      + Number(this.minRating !== undefined) + Number(this.minDiscountPercent !== undefined) + Number(this.inStockOnly);
  }

  protected selectedCategoryName(): string {
    return this.categories().find((category) => category.id === this.selectedCategoryId)?.name ?? 'Category';
  }

  protected priceFilterLabel(): string {
    if (this.minPrice === undefined && this.maxPrice === 999.99) return 'Under ₹1,000';
    if (this.minPrice === 1000 && this.maxPrice === 4999.99) return '₹1,000 to under ₹5,000';
    if (this.minPrice === 5000 && this.maxPrice === undefined) return '₹5,000 and above';
    if (this.minPrice === undefined && this.maxPrice !== undefined) return `Up to ₹${this.maxPrice.toLocaleString('en-IN')}`;
    return 'Price range';
  }

  protected setPriceCeiling(value: number): void {
    if (!Number.isFinite(value) || value < 0 || value > 100000) return;
    this.priceSliderSelection = value;
    this.minPrice = undefined;
    this.maxPrice = value >= 100000 ? undefined : value;
    this.currentPage = 0;
    this.loadProducts();
  }

  protected setAvailability(available: boolean): void {
    this.inStockOnly = available;
    this.currentPage = 0;
    this.loadProducts();
  }

  protected clearSearchQuery(): void {
    this.currentPage = 0;
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { q: null },
      queryParamsHandling: 'merge',
      replaceUrl: true
    });
  }

  /** Reports whether the customer has narrowed the catalog beyond the default view. */
  protected hasActiveFilters(): boolean {
    return Boolean(this.searchQuery || this.selectedCategoryId !== undefined || this.minPrice !== undefined
      || this.maxPrice !== undefined || this.minRating !== undefined || this.inStockOnly
      || this.minDiscountPercent !== undefined
      || this.sortBy !== 'relevance');
  }

  /**
   * Filters the catalog by category chip and resets to the first page.
   *
   * @param categoryId - Optional category identifier, or undefined for all categories
   */
  protected selectCategory(categoryId?: number): void {
    this.selectedCategoryId = categoryId;
    this.currentPage = 0;
    this.loadProducts();
  }

  /**
   * Applies a preset price range filter and reloads the catalog.
   *
   * @param min - Optional minimum price
   * @param max - Optional maximum price
   */
  protected setPriceRange(min?: number, max?: number): void {
    this.minPrice = min;
    this.maxPrice = max;
    this.priceSliderSelection = max ?? 100000;
    this.currentPage = 0;
    this.loadProducts();
  }

  /**
   * Applies a minimum customer rating filter and reloads the catalog.
   *
   * @param rating - Minimum average star rating, or undefined to clear
   */
  protected setMinRating(rating?: number): void {
    this.minRating = rating;
    this.currentPage = 0;
    this.loadProducts();
  }

  protected setMinDiscountPercent(value?: number): void {
    this.minDiscountPercent = value;
    this.currentPage = 0;
    this.loadProducts();
  }

  /**
   * Clears all active search and sidebar filters.
   */
  protected clearFilters(): void {
    this.searchQuery = '';
    this.selectedCategoryId = undefined;
    this.minPrice = undefined;
    this.maxPrice = undefined;
    this.minRating = undefined;
    this.minDiscountPercent = undefined;
    this.inStockOnly = false;
    this.priceSliderSelection = 100000;
    this.sortBy = 'relevance';
    this.currentPage = 0;
    const hasRouteFilters = this.route.snapshot.queryParamMap.keys.length > 0;
    void this.router.navigate(['/'], { queryParams: {}, replaceUrl: true });
    if (!hasRouteFilters) this.loadProducts();
  }

  /**
   * Navigates to the requested zero-based catalog page.
   *
   * @param page - Target zero-based page index
   */
  protected goToPage(page: number): void {
    this.currentPage = page;
    this.loadProducts();
    window.scrollTo({ top: 0, behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' });
  }

  /**
   * Checks whether a product is in the signed-in user's wishlist.
   *
   * @param productId - Product identifier
   * @returns True if saved in wishlist
   */
  protected isInWishlist(productId: number): boolean {
    return this.wishlistService.isInWishlist(productId);
  }

  /**
   * Adds a product to the persistent cart or the bounded anonymous cart.
   *
   * @param productId - Product identifier
   */
  protected handleAddToCart(productId: number): void {
    if (!this.authService.isAuthenticated()) {
      if (this.guestCartService.addItem(productId)) {
        this.toastService.showSuccess('Added to your cart. Sign in to sync it across devices.');
      } else {
        this.toastService.showError('This item is unavailable or the cart quantity limit was reached.');
      }
      return;
    }

    if (this.isAddingToCart(productId)) return;
    this.addingToCartIds.update((ids) => new Set(ids).add(productId));
    this.cartService.addItem({ productId, quantity: 1 }).subscribe({
      next: () => {
        this.addingToCartIds.update((ids) => { const next = new Set(ids); next.delete(productId); return next; });
        this.toastService.showSuccess('Added to your shopping cart.');
      },
      error: (err: Error) => {
        this.addingToCartIds.update((ids) => { const next = new Set(ids); next.delete(productId); return next; });
        this.toastService.showError(err.message);
      }
    });
  }

  /**
   * Toggles a product's presence in the authenticated user's wishlist.
   *
   * @param productId - Product identifier
   */
  protected handleToggleWishlist(productId: number): void {
    if (!this.authService.isAuthenticated()) {
      void this.router.navigate(['/auth/login'], { queryParams: { returnUrl: this.router.url } });
      return;
    }

    if (this.wishlistService.isInWishlist(productId)) {
      this.wishlistService.removeFromWishlist(productId).subscribe({
        next: () => this.toastService.showInfo('Removed from wishlist.'),
        error: (err: Error) => this.toastService.showError(err.message)
      });
    } else {
      this.wishlistService.addToWishlist(productId).subscribe({
        next: () => this.toastService.showSuccess('Saved to your wishlist.'),
        error: (err: Error) => this.toastService.showError(err.message)
      });
    }
  }
}

interface CategoryTile {
  readonly category: CategoryDto;
  readonly imageUrl?: string;
}
