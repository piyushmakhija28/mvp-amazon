import { Routes } from '@angular/router';
import { adminGuard } from './guards/admin.guard';
import { authGuard } from './guards/auth.guard';

/**
 * Lazy-loaded routes for the Marketlane storefront and operations workspace.
 */
export const routes: Routes = [
  {
    path: '',
    loadComponent: () => import('./components/user/home/home.component').then((m) => m.HomeComponent)
  },
  {
    path: 'products/:id',
    loadComponent: () =>
      import('./components/user/product-detail/product-detail.component').then((m) => m.ProductDetailComponent)
  },
  {
    path: 'auth/login',
    loadComponent: () => import('./components/user/auth/auth.component').then((m) => m.AuthComponent)
  },
  {
    path: 'cart',
    canActivate: [authGuard],
    loadComponent: () => import('./components/user/cart/cart.component').then((m) => m.CartComponent)
  },
  {
    path: 'checkout',
    canActivate: [authGuard],
    loadComponent: () => import('./components/user/checkout/checkout.component').then((m) => m.CheckoutComponent)
  },
  {
    path: 'orders',
    canActivate: [authGuard],
    loadComponent: () => import('./components/user/orders/orders.component').then((m) => m.OrdersComponent)
  },
  {
    path: 'account',
    canActivate: [authGuard],
    loadComponent: () => import('./components/user/profile/profile.component').then((m) => m.ProfileComponent)
  },
  {
    path: 'admin',
    canActivate: [adminGuard],
    loadComponent: () => import('./components/admin/shell/admin-shell.component').then((m) => m.AdminShellComponent)
  },
  {
    path: 'admin/:section',
    canActivate: [adminGuard],
    loadComponent: () => import('./components/admin/shell/admin-shell.component').then((m) => m.AdminShellComponent)
  },
  {
    path: '**',
    redirectTo: ''
  }
];
