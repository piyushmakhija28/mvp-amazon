import {
  ChangeDetectionStrategy,
  Component,
  computed,
  HostListener,
  input,
  output,
} from '@angular/core';
import { IconComponent } from './icon/icon.component';

export type BadgeTone = 'neutral' | 'success' | 'warning' | 'danger' | 'info';

const STATUS_TONES: Readonly<Record<string, BadgeTone>> = {
  DELIVERED: 'success', PAID: 'success', REFUNDED: 'success', EXCHANGED: 'success',
  RESOLVED: 'success', CLOSED: 'success', VISIBLE: 'success', ENABLED: 'success',
  APPROVED: 'success', ACTIVE: 'success', COMPLETED: 'success',
  REQUESTED: 'warning', OPEN: 'warning', IN_PROGRESS: 'warning',
  WAITING_ON_CUSTOMER: 'warning', PAYMENT_PENDING: 'warning', PLACED: 'warning',
  LOW: 'warning', MEDIUM: 'warning', PENDING: 'warning',
  ARCHIVED: 'neutral', INACTIVE: 'neutral', CANCELLED: 'danger', DECLINED: 'danger', HIDDEN: 'danger', DISABLED: 'danger',
  URGENT: 'danger', HIGH: 'danger', OUT_OF_STOCK: 'danger', FAILED: 'danger',
};

export function statusBadgeTone(status: string): BadgeTone {
  return STATUS_TONES[status.toUpperCase()] ?? 'info';
}

@Component({
  selector: 'app-badge',
  standalone: true,
  template:
    '<span class="badge" [class]="\'badge badge-\' + resolvedTone()"><ng-content /></span>',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BadgeComponent {
  readonly tone = input<BadgeTone>('neutral');
  readonly status = input<string | null>(null);
  readonly resolvedTone = computed(() =>
    this.status() ? statusBadgeTone(this.status()!) : this.tone(),
  );
}

@Component({
  selector: 'app-skeleton',
  standalone: true,
  template:
    '<span class="skeleton" [class]="\'skeleton skeleton-\' + shape()" aria-hidden="true"></span>',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SkeletonComponent {
  readonly shape = input<'line' | 'tile' | 'circle'>('line');
}

@Component({
  selector: 'app-empty-state',
  standalone: true,
  template: `
    <section class="empty-state">
      <h2>{{ title() }}</h2>
      @if (detail()) {
        <p>{{ detail() }}</p>
      }
      <ng-content />
      @if (actionLabel()) {
        <button class="btn btn-secondary" type="button" (click)="action.emit()">
          {{ actionLabel() }}
        </button>
      }
    </section>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EmptyStateComponent {
  readonly title = input.required<string>();
  readonly detail = input('');
  readonly actionLabel = input('');
  readonly action = output<void>();
}

@Component({
  selector: 'app-field',
  standalone: true,
  template: `
    <div class="form-field">
      <label [attr.for]="controlId()">{{ label() }}</label>
      <ng-content />
      @if (error()) {
        <span class="field-error" [id]="controlId() + '-error'">{{
          error()
        }}</span>
      } @else if (hint()) {
        <span class="field-hint" [id]="controlId() + '-hint'">{{
          hint()
        }}</span>
      }
    </div>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FieldComponent {
  readonly controlId = input.required<string>();
  readonly label = input.required<string>();
  readonly hint = input('');
  readonly error = input('');
}

@Component({
  selector: 'app-drawer',
  standalone: true,
  imports: [IconComponent],
  template: `
    @if (open()) {
      <div class="drawer-backdrop" (click)="close.emit()">
        <aside
          class="drawer-panel"
          role="dialog"
          aria-modal="true"
          [attr.aria-label]="heading()"
          (click)="$event.stopPropagation()"
        >
          <header class="drawer-heading">
            <h2>{{ heading() }}</h2>
            <button
              class="btn btn-ghost"
              type="button"
              aria-label="Close panel"
              (click)="close.emit()"
            >
              <app-icon name="x" />
            </button>
          </header>
          <div class="drawer-content"><ng-content /></div>
        </aside>
      </div>
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DrawerComponent {
  readonly open = input(false);
  readonly heading = input.required<string>();
  readonly close = output<void>();

  @HostListener('document:keydown.escape')
  protected onEscape(): void {
    if (this.open()) this.close.emit();
  }
}

@Component({
  selector: 'app-confirm-dialog',
  standalone: true,
  imports: [IconComponent],
  template: `
    @if (open()) {
      <div class="modal-backdrop" (click)="cancel.emit()">
        <section
          class="modal-dialog"
          role="alertdialog"
          aria-modal="true"
          [attr.aria-label]="heading()"
          (click)="$event.stopPropagation()"
        >
          <header class="dialog-heading">
            <h2>{{ heading() }}</h2>
            <button
              class="btn btn-ghost"
              type="button"
              aria-label="Close dialog"
              (click)="cancel.emit()"
            >
              <app-icon name="x" />
            </button>
          </header>
          <p>{{ detail() }}</p>
          <footer class="dialog-actions">
            <button
              class="btn btn-secondary"
              type="button"
              (click)="cancel.emit()"
            >
              {{ cancelLabel() }}
            </button>
            <button
              class="btn btn-danger"
              type="button"
              (click)="confirm.emit()"
            >
              {{ confirmLabel() }}
            </button>
          </footer>
        </section>
      </div>
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ConfirmDialogComponent {
  readonly open = input(false);
  readonly heading = input.required<string>();
  readonly detail = input.required<string>();
  readonly cancelLabel = input('Cancel');
  readonly confirmLabel = input('Confirm');
  readonly cancel = output<void>();
  readonly confirm = output<void>();

  @HostListener('document:keydown.escape')
  protected onEscape(): void {
    if (this.open()) this.cancel.emit();
  }
}
