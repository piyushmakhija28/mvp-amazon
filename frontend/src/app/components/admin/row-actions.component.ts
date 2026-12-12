import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { IconComponent } from '../shared/icon/icon.component';

@Component({
  selector: 'admin-row-actions',
  standalone: true,
  imports: [IconComponent],
  template: `
    <details class="admin-row-menu">
      <summary [attr.aria-label]="label" title="Actions">
        <app-icon name="more-horizontal" />
      </summary>
      <div class="admin-row-menu__items" (click)="closeAfterAction($event)">
        <ng-content />
      </div>
    </details>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminRowActionsComponent {
  @Input() label = 'Row actions';

  closeAfterAction(event: MouseEvent): void {
    if (event.target instanceof HTMLButtonElement) {
      (event.currentTarget as HTMLElement)
        .closest('details')
        ?.removeAttribute('open');
    }
  }
}
