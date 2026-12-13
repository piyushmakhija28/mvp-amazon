import { CurrencyPipe, DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { AdminWorkspaceService } from '../admin-workspace.service';
import { FormsModule } from '@angular/forms';
import { AdminMobileTableLabelsDirective } from '../mobile-table-labels.directive';
import { AdminRowActionsComponent } from '../row-actions.component';
import { BadgeComponent } from '../../shared/ui-primitives.component';
import { isHttpsImageUrl } from './product-image.utils';

@Component({
  selector: 'admin-products-section',
  standalone: true,
  imports: [
    FormsModule,
    CurrencyPipe,
    AdminMobileTableLabelsDirective,
    AdminRowActionsComponent,
    BadgeComponent,
  ],
  templateUrl: './products-section.component.html',
  styleUrl: './products-section.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminProductsSectionComponent {
  protected readonly workspace = inject(AdminWorkspaceService);
  protected readonly isHttpsImageUrl = isHttpsImageUrl;
  protected readonly failedPreviews = signal<ReadonlySet<string>>(new Set());

  protected previewFailed(url: string): void {
    this.failedPreviews.update((urls) => new Set(urls).add(url));
  }
}
