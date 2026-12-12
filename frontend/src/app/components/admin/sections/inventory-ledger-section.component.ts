import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';

@Component({
  selector: 'admin-inventory-ledger-section',
  standalone: true,
  imports: [FormsModule, DatePipe, AdminMobileTableLabelsDirective],
  templateUrl: './inventory-ledger-section.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AdminInventoryLedgerSectionComponent {
  @Input({ required: true }) context!: Record<string, any>;
}
