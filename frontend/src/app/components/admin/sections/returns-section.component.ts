import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';

@Component({
  selector: 'admin-returns-section',
  standalone: true,
  imports: [FormsModule, CurrencyPipe, AdminMobileTableLabelsDirective],
  templateUrl: './returns-section.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AdminReturnsSectionComponent {
  @Input({ required: true }) context!: Record<string, any>;
}
