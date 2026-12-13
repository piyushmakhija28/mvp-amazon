import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AdminWorkspaceService } from '../admin-workspace.service';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';
import { AdminRowActionsComponent } from '../row-actions.component';
import { BadgeComponent } from '../../shared/ui-primitives.component';
import { StatusLabelPipe } from '../../shared/status-label.pipe';

@Component({
  selector: 'admin-orders-section',
  standalone: true,
  imports: [
    FormsModule,
    CurrencyPipe,
    DatePipe,
    AdminMobileTableLabelsDirective,
    AdminRowActionsComponent,
    BadgeComponent,
    StatusLabelPipe,
  ],
  templateUrl: './orders-section.component.html',
  styleUrl: './orders-section.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminOrdersSectionComponent {
  protected readonly workspace = inject(AdminWorkspaceService);
}
