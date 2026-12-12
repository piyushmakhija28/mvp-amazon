import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';
import { BadgeComponent } from '../../shared/ui-primitives.component';
import { StatusLabelPipe } from '../../shared/status-label.pipe';

@Component({
  selector: 'admin-overview-section',
  standalone: true,
  imports: [FormsModule, CurrencyPipe, DatePipe, AdminMobileTableLabelsDirective, BadgeComponent, StatusLabelPipe],
  templateUrl: './overview-section.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AdminOverviewSectionComponent {
  @Input({ required: true }) context!: Record<string, any>;
}
