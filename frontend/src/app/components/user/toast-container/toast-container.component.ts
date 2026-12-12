import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ToastService } from '../../../services/shared/toast.service';
import { IconComponent } from '../../shared/icon/icon.component';

/**
 * Renders transient global toast notifications at the bottom-right corner of the viewport.
 */
@Component({
  selector: 'app-toast-container',
  standalone: true,
  imports: [IconComponent],
  templateUrl: './toast-container.component.html',
  styleUrl: './toast-container.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ToastContainerComponent {
  protected readonly toastService = inject(ToastService);

  /**
   * Dismisses a toast notification by its identifier.
   *
   * @param id - Unique toast identifier
   */
  protected dismiss(id: number): void {
    this.toastService.dismiss(id);
  }
}
