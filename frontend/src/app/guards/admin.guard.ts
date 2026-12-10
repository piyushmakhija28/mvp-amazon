import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from '../services/user/auth.service';

/**
 * Route guard restricting access to users with the ADMIN role.
 *
 * @param _route - Activated route snapshot
 * @param state - Target router state containing the requested URL
 * @returns True if authenticated as an administrator, or a redirect UrlTree
 */
export const adminGuard: CanActivateFn = (_route, state) => {
  const authService = inject(AuthService);
  const router = inject(Router);

  if (authService.isAuthenticated() && authService.isAdmin()) {
    return true;
  }

  if (!authService.isAuthenticated()) {
    return router.createUrlTree(['/auth/login'], {
      queryParams: { returnUrl: state.url }
    });
  }

  return router.createUrlTree(['/']);
};
