import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';
import { AdminRowActionsComponent } from '../row-actions.component';

@Component({
  selector: 'admin-orders-section',
  standalone: true,
  imports: [
    FormsModule,
    CurrencyPipe,
    DatePipe,
    AdminMobileTableLabelsDirective,
    AdminRowActionsComponent,
  ],
  templateUrl: './orders-section.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminOrdersSectionComponent {
  @Input({ required: true }) context!: Record<string, any>;
}
