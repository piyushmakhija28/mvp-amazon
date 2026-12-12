import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';

@Component({
  selector: 'admin-customers-section',
  standalone: true,
  imports: [AdminMobileTableLabelsDirective],
  templateUrl: './customers-section.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AdminCustomersSectionComponent {
  @Input({ required: true }) context!: Record<string, any>;
}
