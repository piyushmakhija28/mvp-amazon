import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AdminWorkspaceService } from '../admin-workspace.service';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';
import { AdminRowActionsComponent } from '../row-actions.component';
import { BadgeComponent } from '../../shared/ui-primitives.component';

@Component({
  selector: 'admin-categories-section',
  standalone: true,
  imports: [
    FormsModule,
    AdminMobileTableLabelsDirective,
    AdminRowActionsComponent,
    BadgeComponent,
  ],
  templateUrl: './categories-section.component.html',
  styleUrl: './categories-section.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminCategoriesSectionComponent {
  protected readonly workspace = inject(AdminWorkspaceService);
}
