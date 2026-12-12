import { ChangeDetectionStrategy, Component, HostListener, inject, OnInit } from '@angular/core';
import { AdminSectionStylesComponent } from '../admin-section-styles.component';
import { AdminOverviewSectionComponent } from '../sections/overview-section.component';
import { AdminProductsSectionComponent } from '../sections/products-section.component';
import { AdminOrdersSectionComponent } from '../sections/orders-section.component';
import { AdminCustomersSectionComponent } from '../sections/customers-section.component';
import { AdminCategoriesSectionComponent } from '../sections/categories-section.component';
import { AdminCouponsSectionComponent } from '../sections/coupons-section.component';
import { AdminReturnsSectionComponent } from '../sections/returns-section.component';
import { AdminInventoryLedgerSectionComponent } from '../sections/inventory-ledger-section.component';
import { AdminReviewsSectionComponent } from '../sections/reviews-section.component';
import { AdminSupportTicketsSectionComponent } from '../sections/support-tickets-section.component';
import { AdminWorkspaceService } from '../admin-workspace.service';

@Component({
  selector: 'app-admin',
  standalone: true,
  imports: [
    AdminSectionStylesComponent,
    AdminOverviewSectionComponent,
    AdminProductsSectionComponent,
    AdminOrdersSectionComponent,
    AdminCustomersSectionComponent,
    AdminCategoriesSectionComponent,
    AdminCouponsSectionComponent,
    AdminReturnsSectionComponent,
    AdminInventoryLedgerSectionComponent,
    AdminReviewsSectionComponent,
    AdminSupportTicketsSectionComponent
  ],
  providers: [AdminWorkspaceService],
  templateUrl: './admin.component.html',
  styleUrl: './admin.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AdminComponent implements OnInit {
  private readonly workspace = inject(AdminWorkspaceService);
  protected readonly sectionContext = this.workspace as unknown as Record<string, any>;
  protected readonly activeTab = (this.workspace as any).activeTab;

  ngOnInit(): void {
    this.workspace.initialize();
  }

  protected sectionTitle(): string {
    return (this.workspace as any).sectionTitle();
  }

  @HostListener('document:keydown', ['$event'])
  protected handleEscape(event: KeyboardEvent): void {
    this.workspace.handleEscape(event);
  }
}
