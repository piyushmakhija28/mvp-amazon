import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './user/auth.service';
import { CartService } from './user/cart.service';
import { WishlistService } from './user/wishlist.service';

/**
 * Attaches the Bearer JWT access token to outgoing API requests and clears expired sessions on 401 responses.
 *
 * @param req - Outgoing HTTP request
 * @param next - Next handler in the interceptor chain
 * @returns Observable stream of HTTP events
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const cartService = inject(CartService);
  const wishlistService = inject(WishlistService);
  const router = inject(Router);

  const token = authService.getAccessToken();
  const isAuthEndpoint =
    req.url.includes('/api/v1/auth/login') ||
    req.url.includes('/api/v1/auth/signup') ||
    req.url.includes('/api/v1/auth/verify-2fa') ||
    req.url.includes('/api/v1/auth/resend-2fa') ||
    req.url.includes('/api/v1/auth/forgot-password') ||
    req.url.includes('/api/v1/auth/reset-password');
  const isCredentialCheckEndpoint =
    req.url.includes('/api/v1/users/me/change-password') ||
    (req.method === 'PUT' && req.url.endsWith('/api/v1/users/me'));

  const authorizedReq =
    token && !isAuthEndpoint
      ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : req;

  return next(authorizedReq).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401 && !isAuthEndpoint && !isCredentialCheckEndpoint) {
        authService.clearSession();
        cartService.resetLocalCart();
        wishlistService.resetLocalWishlist();
        if (!router.url.startsWith('/auth')) {
          void router.navigate(['/auth/login'], { queryParams: { returnUrl: router.url } });
        }
      }
      return throwError(() => error);
    })
  );
};
