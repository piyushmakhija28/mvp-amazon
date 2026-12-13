import { Injectable, inject } from '@angular/core';
import { Title } from '@angular/platform-browser';
import { RouterStateSnapshot, TitleStrategy } from '@angular/router';

const ADMIN_TITLES: Record<string, string> = {
  products: 'Products', orders: 'Orders', categories: 'Categories', coupons: 'Coupons',
  returns: 'Returns', reviews: 'Reviews', 'inventory-ledger': 'Inventory ledger',
  'inventory-audit': 'Inventory ledger', 'support-tickets': 'Support tickets',
  tickets: 'Support tickets', customers: 'Customers', users: 'Customers'
};

@Injectable()
export class MarketlaneTitleStrategy extends TitleStrategy {
  private readonly title = inject(Title);

  override updateTitle(snapshot: RouterStateSnapshot): void {
    const route = snapshot.root.firstChild;
    if (route?.routeConfig?.path?.startsWith('admin')) {
      const section = route.paramMap.get('section');
      this.title.setTitle(`${section ? (ADMIN_TITLES[section] ?? 'Overview') : 'Overview'} · Admin · Marketlane`);
      return;
    }
    this.title.setTitle(`${this.buildTitle(snapshot) ?? 'Home'} · Marketlane`);
  }
}
