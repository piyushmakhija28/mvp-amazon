import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AdminWorkspaceService } from '../admin-workspace.service';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';
import { AdminRowActionsComponent } from '../row-actions.component';
import { BadgeComponent } from '../../shared/ui-primitives.component';

@Component({
  selector: 'admin-coupons-section',
  standalone: true,
  imports: [
    FormsModule,
    CurrencyPipe,
    AdminMobileTableLabelsDirective,
    AdminRowActionsComponent,
    BadgeComponent,
  ],
  templateUrl: './coupons-section.component.html',
  styleUrl: './coupons-section.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminCouponsSectionComponent {
  protected readonly workspace = inject(AdminWorkspaceService);
}
