import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AdminWorkspaceService } from '../admin-workspace.service';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';
import { AdminRowActionsComponent } from '../row-actions.component';
import { BadgeComponent } from '../../shared/ui-primitives.component';
import { StatusLabelPipe } from '../../shared/status-label.pipe';

@Component({
  selector: 'admin-returns-section',
  standalone: true,
  imports: [
    FormsModule,
    CurrencyPipe,
    AdminMobileTableLabelsDirective,
    AdminRowActionsComponent,
    BadgeComponent,
    StatusLabelPipe,
  ],
  templateUrl: './returns-section.component.html',
  styleUrl: './returns-section.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminReturnsSectionComponent {
  protected readonly workspace = inject(AdminWorkspaceService);
}
