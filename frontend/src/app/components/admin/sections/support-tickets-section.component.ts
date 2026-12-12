import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';
import { AdminRowActionsComponent } from '../row-actions.component';
import { BadgeComponent } from '../../shared/ui-primitives.component';
import { StatusLabelPipe } from '../../shared/status-label.pipe';

@Component({
  selector: 'admin-support-tickets-section',
  standalone: true,
  imports: [
    FormsModule,
    DatePipe,
    AdminMobileTableLabelsDirective,
    AdminRowActionsComponent,
    BadgeComponent,
    StatusLabelPipe,
  ],
  templateUrl: './support-tickets-section.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminSupportTicketsSectionComponent {
  @Input({ required: true }) context!: Record<string, any>;
}
