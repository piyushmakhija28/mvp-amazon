import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AdminWorkspaceService } from '../admin-workspace.service';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';
import { BadgeComponent } from '../../shared/ui-primitives.component';
import { StatusLabelPipe } from '../../shared/status-label.pipe';

@Component({
  selector: 'admin-overview-section',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, AdminMobileTableLabelsDirective, BadgeComponent, StatusLabelPipe],
  templateUrl: './overview-section.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AdminOverviewSectionComponent {
  protected readonly workspace = inject(AdminWorkspaceService);
}
