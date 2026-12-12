import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';

@Component({
  selector: 'admin-overview-section',
  standalone: true,
  imports: [FormsModule, CurrencyPipe, DatePipe, AdminMobileTableLabelsDirective],
  templateUrl: './overview-section.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AdminOverviewSectionComponent {
  @Input({ required: true }) context!: Record<string, any>;
}
