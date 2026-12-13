import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { Title } from '@angular/platform-browser';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import type { PageMetadata, ProductDto, ProductSummaryDto, ReviewDto } from '../../../dto/shared';
import type { ReviewCreateForm, ReviewUpdateForm } from '../../../forms/shared/review.form';
import { ProductService } from '../../../services/shared/product.service';
import { LOW_STOCK_THRESHOLD } from '../../../config/store-policy';
import { ToastService } from '../../../services/shared/toast.service';
import { AuthService } from '../../../services/user/auth.service';
import { CartService } from '../../../services/user/cart.service';
import { GuestCartService } from '../../../services/user/guest-cart.service';
import { WishlistService } from '../../../services/user/wishlist.service';
import { StarRatingComponent } from '../star-rating/star-rating.component';
import { IconComponent } from '../../shared/icon/icon.component';
import { SkeletonComponent } from '../../shared/ui-primitives.component';
import { ProductGalleryComponent } from './product-gallery.component';
import { ProductBuyBoxComponent } from './product-buy-box.component';

/**
 * Product detail page displaying image gallery, specifications, buy box, and customer reviews.
 */
@Component({
  selector: 'app-product-detail',
  standalone: true,
  imports: [RouterLink, FormsModule, DatePipe, CurrencyPipe, StarRatingComponent, IconComponent, SkeletonComponent,
    ProductGalleryComponent, ProductBuyBoxComponent],
  templateUrl: './product-detail.component.html',
  styleUrl: './product-detail.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ProductDetailComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  private readonly title = inject(Title);
  private readonly router = inject(Router);
  private readonly productService = inject(ProductService);
  private readonly cartService = inject(CartService);
  private readonly guestCartService = inject(GuestCartService);
  private readonly wishlistService = inject(WishlistService);
  private readonly toastService = inject(ToastService);

  protected readonly authService = inject(AuthService);
  protected readonly product = signal<ProductDto | null>(null);
  protected readonly related = signal<readonly ProductSummaryDto[]>([]);
  protected readonly reviews = signal<readonly ReviewDto[]>([]);
  protected readonly reviewsPage = signal<PageMetadata | null>(null);
  protected readonly reviewsLoading = signal<boolean>(true);
  protected readonly reviewsError = signal<string | null>(null);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly activeImage = signal<string>('');
  protected readonly failedImageUrls = signal<ReadonlySet<string>>(new Set());
  protected readonly activeDetailTab = signal<'details' | 'reviews'>('details');
  protected readonly ratingBreakdown = [5, 4, 3, 2, 1] as const;
  protected readonly loading = signal<boolean>(true);
  protected readonly addingToCart = signal<boolean>(false);
  protected readonly submittingReview = signal<boolean>(false);
  protected readonly editingReviewId = signal<number | null>(null);
  protected readonly savingReviewEdit = signal<boolean>(false);

  protected readonly galleryImages = computed<readonly string[]>(() => {
    const prod = this.product();
    if (!prod) {
      return [];
    }
    const urls = [prod.imageUrl, ...(prod.galleryUrls ?? [])].filter(
      (url): url is string => Boolean(url)
    );
    return Array.from(new Set(urls));
  });

  protected quantity = 1;
  protected readonly quantityOptions = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10] as const;
  protected reviewRating = 5;
  protected reviewTitle = '';
  protected reviewComment = '';
  protected editReviewRating = 5;
  protected editReviewTitle = '';
  protected editReviewComment = '';
  private currentProductId: number | null = null;
  private productRequestId = 0;
  private reviewsRequestId = 0;

  /**
   * Loads product details and customer reviews for the route product ID.
   */
  ngOnInit(): void {
    this.route.paramMap.subscribe((params) => {
      const id = Number(params.get('id'));
      if (!Number.isFinite(id) || id <= 0) {
        void this.router.navigate(['/']);
        return;
      }
      this.currentProductId = id;
      this.related.set([]);
      this.productService.relatedProducts(id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
        next: (products) => { if (this.currentProductId === id) this.related.set(products); },
        error: () => { if (this.currentProductId === id) this.related.set([]); },
      });
      this.quantity = 1;
      this.activeDetailTab.set('details');
      this.reviewRating = 5;
      this.reviewTitle = '';
      this.reviewComment = '';
      this.loadProduct(id);
      this.loadReviews(id, 0);
    });
  }

  /**
   * Selects an image URL to display as the main gallery preview.
   *
   * @param url - Image URL to preview
   */
  protected selectImage(url: string): void {
    this.activeImage.set(url);
  }

  protected hasComfortableStock(product: ProductDto): boolean {
    return product.availableStockQuantity > LOW_STOCK_THRESHOLD;
  }

  protected hasAvailableStock(product: ProductDto): boolean {
    return product.availableStockQuantity > 0;
  }

  protected maxQuantity(product: ProductDto): number {
    return Math.min(this.quantityOptions[this.quantityOptions.length - 1], product.availableStockQuantity);
  }

  protected changeQuantity(product: ProductDto, change: number): void {
    this.quantity = Math.max(1, Math.min(this.maxQuantity(product), this.quantity + change));
  }

  protected clampQuantity(product: ProductDto): void {
    this.quantity = Math.max(1, Math.min(this.maxQuantity(product), Number(this.quantity) || 1));
  }

  protected ratingCount(product: ProductDto, rating: number): number {
    return product.ratingHistogram[rating] ?? 0;
  }

  protected ratingBarWidth(product: ProductDto, rating: number): number {
    if (product.reviewCount <= 0) return 0;
    return Math.min(100, (this.ratingCount(product, rating) / product.reviewCount) * 100);
  }

  protected handleImageError(url: string): void {
    this.failedImageUrls.update((failed) => new Set(failed).add(url));
  }

  protected retryProduct(): void {
    if (this.currentProductId !== null) this.loadProduct(this.currentProductId);
  }

  protected retryReviews(): void {
    if (this.currentProductId !== null) this.loadReviews(this.currentProductId, this.reviewsPage()?.page ?? 0);
  }

  protected changeReviewsPage(page: number): void {
    const metadata = this.reviewsPage();
    if (metadata && page >= 0 && page < metadata.totalPages && this.currentProductId !== null) {
      this.loadReviews(this.currentProductId, page);
    }
  }

  /**
   * Adds the selected quantity of the product to the shopping cart.
   *
   * @param navigateToCheckout - When true, redirects straight to checkout after adding
   */
  protected addToCart(navigateToCheckout = false): void {
    const prod = this.product();
    if (!prod || this.addingToCart()) {
      return;
    }
    if (!this.authService.isAuthenticated()) {
      if (this.guestCartService.addItem(prod.id, this.quantity)) {
        if (navigateToCheckout) {
          void this.router.navigate(['/checkout']);
        } else {
          this.toastService.showSuccess('Added to your bag. Sign in to sync it across devices.');
        }
      } else {
        this.toastService.showError('This item is unavailable or the bag quantity limit was reached.');
      }
      return;
    }

    this.addingToCart.set(true);
    this.cartService.addItem({ productId: prod.id, quantity: this.quantity }).subscribe({
      next: () => {
        this.addingToCart.set(false);
        if (navigateToCheckout) {
          void this.router.navigate(['/checkout']);
        } else {
          this.toastService.showSuccess('Added to your bag.');
        }
      },
      error: (err: Error) => {
        this.addingToCart.set(false);
        this.toastService.showError(err.message);
      }
    });
  }

  /**
   * Toggles the product in the user's wishlist.
   */
  protected toggleWishlist(): void {
    const prod = this.product();
    if (!prod) {
      return;
    }
    if (!this.authService.isAuthenticated()) {
      void this.router.navigate(['/auth/login'], { queryParams: { returnUrl: this.router.url } });
      return;
    }

    if (this.wishlistService.isInWishlist(prod.id)) {
      this.wishlistService.removeFromWishlist(prod.id).subscribe({
        next: () => this.toastService.showInfo('Removed from saved items.'),
        error: (err: Error) => this.toastService.showError(err.message)
      });
    } else {
      this.wishlistService.addToWishlist(prod.id).subscribe({
        next: () => this.toastService.showSuccess('Saved for later.'),
        error: (err: Error) => this.toastService.showError(err.message)
      });
    }
  }

  /**
   * Submits a new customer review for the current product.
   */
  protected submitReview(): void {
    const prod = this.product();
    if (!prod) {
      return;
    }
    if (!this.reviewTitle.trim() || !this.reviewComment.trim()) {
      this.toastService.showWarning('Please enter a review headline and comment.');
      return;
    }

    const form: ReviewCreateForm = {
      rating: this.reviewRating,
      title: this.reviewTitle.trim(),
      comment: this.reviewComment.trim()
    };

    this.submittingReview.set(true);
    this.productService.createReview(prod.id, form).subscribe({
      next: (created) => {
        this.reviewTitle = '';
        this.reviewComment = '';
        this.reviewRating = 5;
        this.submittingReview.set(false);
        this.loadReviews(prod.id, 0);
        this.toastService.showSuccess('Review submitted.');
      },
      error: (err: Error) => {
        this.submittingReview.set(false);
        this.toastService.showError(err.message);
      }
    });
  }

  protected isReviewOwner(review: ReviewDto): boolean {
    return this.authService.currentUser()?.id === review.userId;
  }

  protected beginReviewEdit(review: ReviewDto): void {
    this.editingReviewId.set(review.id);
    this.editReviewRating = review.rating;
    this.editReviewTitle = review.title;
    this.editReviewComment = review.comment;
  }

  protected saveReviewEdit(reviewId: number): void {
    const form: ReviewUpdateForm = {
      rating: Number(this.editReviewRating),
      title: this.editReviewTitle.trim(),
      comment: this.editReviewComment.trim()
    };
    if (!form.title || !form.comment) {
      this.toastService.showWarning('Enter a review headline and comment.');
      return;
    }

    this.savingReviewEdit.set(true);
    this.productService.updateReview(reviewId, form).subscribe({
      next: (updated) => {
        this.editingReviewId.set(null);
        this.savingReviewEdit.set(false);
        this.loadReviews(updated.productId, this.reviewsPage()?.page ?? 0);
        this.toastService.showSuccess('Review updated.');
      },
      error: (error: Error) => {
        this.savingReviewEdit.set(false);
        this.toastService.showError(error.message);
      }
    });
  }

  protected deleteReview(review: ReviewDto): void {
    if (!window.confirm('Delete your review for this product?')) {
      return;
    }
    this.productService.deleteReview(review.id).subscribe({
      next: () => {
        const currentPage = this.reviewsPage();
        const targetPage = currentPage && this.reviews().length === 1 && currentPage.page > 0 ? currentPage.page - 1 : currentPage?.page ?? 0;
        this.reviews.update((list) => list.filter((item) => item.id !== review.id));
        if (this.currentProductId !== null) this.loadReviews(this.currentProductId, targetPage);
        this.toastService.showInfo('Review deleted.');
      },
      error: (error: Error) => this.toastService.showError(error.message)
    });
  }

  /**
   * Returns whether the current product is saved in the user's wishlist.
   *
   * @returns True if saved in wishlist
   */
  protected isSaved(): boolean {
    const prod = this.product();
    return prod ? this.wishlistService.isInWishlist(prod.id) : false;
  }

  private loadProduct(id: number): void {
    const requestId = ++this.productRequestId;
    this.loading.set(true);
    this.errorMessage.set(null);
    this.product.set(null);
    this.productService.getProductById(id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (prod) => {
        if (requestId !== this.productRequestId) return;
        this.product.set(prod);
        this.title.setTitle(`${prod.title} · Marketlane`);
        this.failedImageUrls.set(new Set());
        this.activeImage.set(prod.imageUrl ?? prod.galleryUrls?.[0] ?? '');
        this.loading.set(false);
      },
      error: (err: Error) => {
        if (requestId !== this.productRequestId) return;
        this.loading.set(false);
        this.errorMessage.set(err.message || 'The product could not be loaded. Check your connection and try again.');
      }
    });
  }

  private loadReviews(id: number, pageNumber = 0): void {
    const requestId = ++this.reviewsRequestId;
    this.reviewsLoading.set(true);
    this.reviewsError.set(null);
    this.reviews.set([]);
    this.reviewsPage.set(null);
    this.productService.listReviews(id, pageNumber).subscribe({
      next: (page) => {
        if (requestId !== this.reviewsRequestId) return;
        this.reviews.set(page.content);
        this.reviewsPage.set(page.pagination);
        this.reviewsLoading.set(false);
      },
      error: (err: Error) => {
        if (requestId !== this.reviewsRequestId) return;
        this.reviews.set([]);
        this.reviewsPage.set(null);
        this.reviewsLoading.set(false);
        this.reviewsError.set(err.message || 'Reviews could not be loaded.');
      }
    });
  }
}
