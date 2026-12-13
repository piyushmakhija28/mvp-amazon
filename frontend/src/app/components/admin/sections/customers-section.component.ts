import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AdminWorkspaceService } from '../admin-workspace.service';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';
import { AdminRowActionsComponent } from '../row-actions.component';
import { BadgeComponent } from '../../shared/ui-primitives.component';

@Component({
  selector: 'admin-customers-section',
  standalone: true,
  imports: [
    FormsModule,
    AdminMobileTableLabelsDirective,
    AdminRowActionsComponent,
    BadgeComponent,
  ],
  templateUrl: './customers-section.component.html',
  styleUrl: './customers-section.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminCustomersSectionComponent {
  protected readonly workspace = inject(AdminWorkspaceService);
}
