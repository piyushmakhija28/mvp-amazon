import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AdminWorkspaceService } from '../admin-workspace.service';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';
import { BadgeComponent } from '../../shared/ui-primitives.component';
import { StatusLabelPipe } from '../../shared/status-label.pipe';

@Component({
  selector: 'admin-inventory-ledger-section',
  standalone: true,
  imports: [FormsModule, DatePipe, AdminMobileTableLabelsDirective, BadgeComponent, StatusLabelPipe],
  templateUrl: './inventory-ledger-section.component.html',
  styleUrl: './inventory-ledger-section.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AdminInventoryLedgerSectionComponent {
  protected readonly workspace = inject(AdminWorkspaceService);
}
