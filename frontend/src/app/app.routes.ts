import { Routes } from '@angular/router';
import { adminGuard } from './guards/admin.guard';
import { authGuard } from './guards/auth.guard';
import { AdminProductsStore } from './components/admin/admin-products.store';
import { AdminOrdersStore } from './components/admin/admin-orders.store';

/**
 * Lazy-loaded routes for the Marketlane storefront and operations workspace.
 */
export const routes: Routes = [
  {
    path: '',
    title: 'Home',
    loadComponent: () => import('./components/user/home/home.component').then((m) => m.HomeComponent)
  },
  {
    path: 'products/:id',
    title: 'Product',
    loadComponent: () =>
      import('./components/user/product-detail/product-detail.component').then((m) => m.ProductDetailComponent)
  },
  {
    path: 'auth/login',
    title: 'Sign in',
    loadComponent: () => import('./components/user/auth/auth.component').then((m) => m.AuthComponent)
  },
  {
    path: 'cart',
    title: 'Bag',
    canActivate: [authGuard],
    loadComponent: () => import('./components/user/cart/cart.component').then((m) => m.CartComponent)
  },
  {
    path: 'checkout',
    title: 'Checkout',
    data: { minimalChrome: true },
    canActivate: [authGuard],
    loadComponent: () => import('./components/user/checkout/checkout.component').then((m) => m.CheckoutComponent)
  },
  {
    path: 'orders/:orderId',
    title: 'Orders',
    canActivate: [authGuard],
    loadComponent: () => import('./components/user/orders/orders.component').then((m) => m.OrdersComponent)
  },
  {
    path: 'orders',
    title: 'Orders',
    canActivate: [authGuard],
    loadComponent: () => import('./components/user/orders/orders.component').then((m) => m.OrdersComponent)
  },
  {
    path: 'account',
    title: 'Account',
    canActivate: [authGuard],
    loadComponent: () => import('./components/user/profile/profile.component').then((m) => m.ProfileComponent)
  },
  {
    path: 'admin',
    providers: [AdminProductsStore, AdminOrdersStore],
    canActivate: [adminGuard],
    loadComponent: () => import('./components/admin/shell/admin-shell.component').then((m) => m.AdminShellComponent)
  },
  {
    path: 'admin/:section',
    providers: [AdminProductsStore, AdminOrdersStore],
    canActivate: [adminGuard],
    loadComponent: () => import('./components/admin/shell/admin-shell.component').then((m) => m.AdminShellComponent)
  },
  {
    path: '**',
    redirectTo: ''
  }
];
