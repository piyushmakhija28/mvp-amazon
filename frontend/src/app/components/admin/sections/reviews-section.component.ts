import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';
import { AdminRowActionsComponent } from '../row-actions.component';

@Component({
  selector: 'admin-reviews-section',
  standalone: true,
  imports: [
    FormsModule,
    AdminMobileTableLabelsDirective,
    AdminRowActionsComponent,
  ],
  templateUrl: './reviews-section.component.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminReviewsSectionComponent {
  @Input({ required: true }) context!: Record<string, any>;
}
