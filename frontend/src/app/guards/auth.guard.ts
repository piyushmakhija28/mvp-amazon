import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/user/auth.service';

/**
 * Route guard restricting access to authenticated users and redirecting guests to login.
 *
 * @param _route - Activated route snapshot
 * @param state - Target router state containing the requested URL
 * @returns True if authenticated, or a UrlTree redirecting to login
 */
export const authGuard: CanActivateFn = (_route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.isAuthenticated()) {
    return true;
  }

  return router.createUrlTree(['/auth/login'], {
    queryParams: { returnUrl: state.url }
  });
};
