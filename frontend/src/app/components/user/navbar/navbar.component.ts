import { CommonModule } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  HostListener,
  OnInit,
  ViewChild,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  catchError,
  debounceTime,
  distinctUntilChanged,
  filter,
  forkJoin,
  of,
  switchMap,
} from 'rxjs';
import { Subject } from 'rxjs';
import type { CategoryDto, ProductSummaryDto } from '../../../dto/shared';
import { ProductService } from '../../../services/shared/product.service';
import { AuthService } from '../../../services/user/auth.service';
import { CartService } from '../../../services/user/cart.service';
import { GuestCartService } from '../../../services/user/guest-cart.service';
import { WishlistService } from '../../../services/user/wishlist.service';
import { ToastService } from '../../../services/shared/toast.service';
import { IconComponent } from '../../shared/icon/icon.component';
import { SkeletonComponent } from '../../shared/ui-primitives.component';
import {
  FREE_SHIPPING_THRESHOLD,
  MAX_CART_LINE_QUANTITY,
  STANDARD_DELIVERY_FEE,
} from '../../../config/store-policy';

/**
 * Marketlane marketplace header with catalog search, account navigation, and cart status.
 */
@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [
    CommonModule,
    RouterLink,
    FormsModule,
    IconComponent,
    SkeletonComponent,
  ],
  templateUrl: './navbar.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NavbarComponent implements OnInit {
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly productService = inject(ProductService);

  protected readonly authService = inject(AuthService);
  protected readonly cartService = inject(CartService);
  protected readonly guestCartService = inject(GuestCartService);
  protected readonly wishlistService = inject(WishlistService);
  private readonly toastService = inject(ToastService);
  @ViewChild('cartClose')
  private cartCloseButton?: ElementRef<HTMLButtonElement>;

  protected readonly categories = signal<readonly CategoryDto[]>([]);
  protected readonly suggestions = signal<readonly ProductSummaryDto[]>([]);
  protected readonly suggestionsOpen = signal(false);
  protected readonly activeSuggestionIndex = signal(-1);
  private readonly searchInput$ = new Subject<string>();
  protected readonly isAdminRoute = signal(
    this.router.url.startsWith('/admin'),
  );
  protected readonly cartDrawerOpen = signal(false);
  protected readonly guestCartRows = signal<readonly GuestCartPreview[]>([]);
  protected readonly guestCartLoading = signal(false);
  protected readonly guestCartSubtotal = computed(() =>
    this.guestCartRows().reduce((sum, row) => sum + row.lineTotal, 0),
  );
  protected readonly guestDeliveryFee = computed(() =>
    this.guestCartSubtotal() <= 0 ||
    this.guestCartSubtotal() >= FREE_SHIPPING_THRESHOLD
      ? 0
      : STANDARD_DELIVERY_FEE,
  );
  protected readonly guestFreeShippingRemaining = computed(() =>
    Math.max(0, FREE_SHIPPING_THRESHOLD - this.guestCartSubtotal()),
  );
  protected readonly deliveryThreshold = FREE_SHIPPING_THRESHOLD;
  protected readonly cartLineQuantityLimit = MAX_CART_LINE_QUANTITY;
  protected readonly mobileNavOpen = signal(false);
  protected readonly accountMenuOpen = signal(false);
  protected readonly mobileSearchOpen = signal(false);
  private previousFocus: HTMLElement | null = null;
  protected searchQuery = '';
  protected selectedCategoryId = '';

  @HostListener('document:keydown', ['$event'])
  protected handleDrawerKeyboard(event: KeyboardEvent): void {
    if (!this.cartDrawerOpen()) return;
    if (event.key === 'Escape') {
      event.preventDefault();
      this.closeCartDrawer();
      return;
    }
    if (event.key !== 'Tab') return;
    const focusable = Array.from(
      document.querySelectorAll<HTMLElement>(
        [
          '.cart-drawer button:not(:disabled)',
          '.cart-drawer a[href]',
          '.cart-drawer input:not(:disabled)',
          '.cart-drawer select:not(:disabled)',
          '.cart-drawer [tabindex]:not([tabindex="-1"])',
        ].join(', '),
      ),
    );
    if (!focusable.length) {
      event.preventDefault();
      return;
    }
    const first = focusable[0];
    const last = focusable[focusable.length - 1];
    if (event.shiftKey && document.activeElement === first) {
      event.preventDefault();
      last.focus();
    } else if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault();
      first.focus();
    }
  }

  /**
   * Initializes catalog categories and hydrates cart and wishlist counts for signed-in users.
   */
  ngOnInit(): void {
    this.router.events
      .pipe(
        filter(
          (event): event is NavigationEnd => event instanceof NavigationEnd,
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((event) => {
        this.isAdminRoute.set(event.urlAfterRedirects.startsWith('/admin'));
        this.syncSearchFromUrl(event.urlAfterRedirects);
      });

    this.syncSearchFromUrl(this.router.url);

    this.searchInput$
      .pipe(
        debounceTime(180),
        distinctUntilChanged(),
        switchMap((query) =>
          query.length < 2
            ? of([])
            : this.productService
                .suggestProducts(query)
                .pipe(catchError(() => of([]))),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((matches) => {
        this.suggestions.set(matches);
        this.activeSuggestionIndex.set(-1);
      });

    if (!this.isAdminRoute()) {
      this.productService.listCategories().subscribe({
        next: (cats) => this.categories.set(cats),
        error: () => undefined,
      });
    }

    if (this.authService.isAuthenticated() && !this.authService.isAdmin()) {
      this.cartService.loadCart().subscribe({ error: () => undefined });
      this.wishlistService.loadWishlist().subscribe({ error: () => undefined });
    }
  }

  /**
   * Navigates to the catalog view using the entered search keyword and selected category.
   */
  protected onSearchSubmit(): void {
    const activeSuggestion = this.suggestions()[this.activeSuggestionIndex()];
    if (this.suggestionsOpen() && activeSuggestion) {
      this.openSuggestedProduct(activeSuggestion.id);
      return;
    }
    const queryParams: Record<string, string | number> = {};
    const trimmed = this.searchQuery.trim();
    if (trimmed) {
      queryParams['q'] = trimmed;
    }
    if (this.selectedCategoryId) {
      queryParams['categoryId'] = Number(this.selectedCategoryId);
    }
    this.suggestionsOpen.set(false);
    void this.router.navigate(['/'], { queryParams });
  }

  protected onSearchInput(value: string): void {
    this.searchQuery = value;
    this.suggestionsOpen.set(value.trim().length >= 2);
    this.activeSuggestionIndex.set(-1);
    this.searchInput$.next(value.trim());
  }

  protected onSearchKeydown(event: KeyboardEvent): void {
    if (event.key === 'Escape') {
      this.closeSuggestions();
      return;
    }

    const results = this.suggestions();
    if (!this.suggestionsOpen() || results.length === 0) return;

    if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault();
      const step = event.key === 'ArrowDown' ? 1 : -1;
      const current = this.activeSuggestionIndex();
      const next =
        current < 0
          ? step > 0
            ? 0
            : results.length - 1
          : Math.max(0, Math.min(results.length - 1, current + step));
      this.activeSuggestionIndex.set(next);
    } else if (event.key === 'Enter' && this.activeSuggestionIndex() >= 0) {
      event.preventDefault();
      this.openSuggestedProduct(results[this.activeSuggestionIndex()].id);
    }
  }

  protected activeSuggestionOptionId(): string | null {
    const product = this.suggestions()[this.activeSuggestionIndex()];
    return this.suggestionsOpen() && product
      ? `nav-search-option-${product.id}`
      : null;
  }

  protected openSuggestedProduct(productId: number): void {
    this.suggestionsOpen.set(false);
    this.activeSuggestionIndex.set(-1);
    void this.router.navigate(['/products', productId]);
  }

  protected closeSuggestions(): void {
    this.suggestionsOpen.set(false);
    this.activeSuggestionIndex.set(-1);
  }

  protected toggleAccountMenu(): void {
    this.accountMenuOpen.update((open) => !open);
  }
  protected toggleMobileNav(): void {
    this.mobileNavOpen.update((open) => !open);
  }
  protected toggleMobileSearch(): void {
    this.mobileSearchOpen.update((open) => !open);
    if (!this.mobileSearchOpen()) this.closeSuggestions();
  }
  protected closeNavigation(): void {
    this.mobileNavOpen.set(false);
    this.accountMenuOpen.set(false);
  }
  protected selectCategory(categoryId?: number): void {
    this.closeNavigation();
    void this.router.navigate(['/'], {
      queryParams: categoryId ? { categoryId } : {},
    });
  }

  protected openCartDrawer(): void {
    if (this.isAdminRoute()) return;
    this.previousFocus =
      document.activeElement instanceof HTMLElement
        ? document.activeElement
        : null;
    this.cartDrawerOpen.set(true);
    if (this.authService.isAuthenticated()) {
      this.cartService.loadCart().subscribe({ error: () => undefined });
    } else {
      this.loadGuestCartPreview();
    }
    queueMicrotask(() => this.cartCloseButton?.nativeElement.focus());
  }

  protected closeCartDrawer(): void {
    this.cartDrawerOpen.set(false);
    this.previousFocus?.focus();
    this.previousFocus = null;
  }

  protected retryCartLoad(): void {
    this.cartService
      .loadCart()
      .subscribe({
        error: (error: Error) => this.toastService.showError(error.message),
      });
  }

  protected updateAuthQuantity(itemId: number, quantity: number): void {
    this.cartService
      .updateItem(itemId, { quantity })
      .subscribe({
        error: (error: Error) => this.toastService.showError(error.message),
      });
  }

  protected removeAuthItem(itemId: number): void {
    this.cartService
      .removeItem(itemId)
      .subscribe({
        error: (error: Error) => this.toastService.showError(error.message),
      });
  }

  protected updateGuestQuantity(productId: number, quantity: number): void {
    if (quantity <= 0) this.guestCartService.removeItem(productId);
    else
      this.guestCartService.setQuantity(
        productId,
        Math.min(quantity, MAX_CART_LINE_QUANTITY),
      );
    this.loadGuestCartPreview();
  }

  protected goToCartOrCheckout(): void {
    this.closeCartDrawer();
    void this.router.navigate([
      this.authService.isAuthenticated() ? '/checkout' : '/cart',
    ]);
  }

  private loadGuestCartPreview(): void {
    const lines = this.guestCartService.items();
    if (!lines.length) {
      this.guestCartRows.set([]);
      this.guestCartLoading.set(false);
      return;
    }
    this.guestCartLoading.set(true);
    forkJoin(
      lines.map((line) =>
        this.productService
          .getProductById(line.productId)
          .pipe(catchError(() => of(null))),
      ),
    )
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((products) => {
        this.guestCartRows.set(
          products.flatMap((product) => {
            if (!product) return [];
            const line = lines.find((item) => item.productId === product.id);
            return line
              ? [
                  {
                    productId: product.id,
                    title: product.title,
                    imageUrl: product.imageUrl,
                    price: product.price,
                    quantity: line.quantity,
                    stock: product.availableStockQuantity,
                    lineTotal: product.price * line.quantity,
                  },
                ]
              : [];
          }),
        );
        this.guestCartLoading.set(false);
      });
  }

  private syncSearchFromUrl(url: string): void {
    const params = this.router.parseUrl(url).queryParams;
    this.searchQuery = typeof params['q'] === 'string' ? params['q'] : '';
    this.selectedCategoryId =
      params['categoryId'] === undefined ? '' : String(params['categoryId']);
  }

  /**
   * Signs the current user out and resets local cart and wishlist state.
   */
  protected onLogout(): void {
    this.cartService.resetLocalCart();
    this.wishlistService.resetLocalWishlist();
    this.authService.logout();
  }
}

interface GuestCartPreview {
  readonly productId: number;
  readonly title: string;
  readonly imageUrl?: string;
  readonly price: number;
  readonly quantity: number;
  readonly stock: number;
  readonly lineTotal: number;
}
