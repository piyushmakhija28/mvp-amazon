import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';

@Component({
  selector: 'admin-categories-section',
  standalone: true,
  imports: [FormsModule, AdminMobileTableLabelsDirective],
  templateUrl: './categories-section.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AdminCategoriesSectionComponent {
  @Input({ required: true }) context!: Record<string, any>;
}
