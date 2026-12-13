import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AdminWorkspaceService } from '../admin-workspace.service';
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
  styleUrl: './support-tickets-section.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminSupportTicketsSectionComponent {
  protected readonly workspace = inject(AdminWorkspaceService);
}
