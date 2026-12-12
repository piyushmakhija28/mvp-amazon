import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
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
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminCouponsSectionComponent {
  @Input({ required: true }) context!: Record<string, any>;
}
