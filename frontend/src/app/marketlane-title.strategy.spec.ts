import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { convertToParamMap, RouterStateSnapshot } from '@angular/router';
import { MarketlaneTitleStrategy } from './marketlane-title.strategy';

describe('MarketlaneTitleStrategy', () => {
  it('uses the section name for admin routes and the route title for storefront routes', () => {
    TestBed.configureTestingModule({ providers: [MarketlaneTitleStrategy] });
    const strategy = TestBed.inject(MarketlaneTitleStrategy);
    const title = TestBed.inject(Title);
    const snapshot = (path: string, section?: string): RouterStateSnapshot => ({
      root: { firstChild: { routeConfig: { path }, paramMap: convertToParamMap({ section }) } }
    }) as unknown as RouterStateSnapshot;
    strategy.updateTitle(snapshot('admin/:section', 'inventory-ledger'));
    expect(title.getTitle()).toBe('Inventory ledger · Admin · Marketlane');
    spyOn(strategy, 'buildTitle').and.returnValue('Bag');
    strategy.updateTitle(snapshot('cart'));
    expect(title.getTitle()).toBe('Bag · Marketlane');
  });
});
