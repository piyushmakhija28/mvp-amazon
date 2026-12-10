import { Injectable, signal } from '@angular/core';

/**
 * Severity levels supported by toast notifications.
 */
export type ToastSeverity = 'success' | 'error' | 'warning' | 'info';

/**
 * Immutable toast notification model rendered by the toast container.
 */
export interface ToastMessage {
  readonly id: number;
  readonly severity: ToastSeverity;
  readonly message: string;
}

/**
 * Global notification service managing transient toast messages via Signals.
 */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private readonly _toasts = signal<readonly ToastMessage[]>([]);
  private nextId = 1;

  /**
   * Read-only signal of active toast notifications.
   */
  readonly toasts = this._toasts.asReadonly();

  /**
   * Displays a success toast notification.
   *
   * @param message - Human-readable confirmation text
   */
  showSuccess(message: string): void {
    this.enqueue('success', message);
  }

  /**
   * Displays an error toast notification.
   *
   * @param message - Human-readable error summary
   */
  showError(message: string): void {
    this.enqueue('error', message);
  }

  /**
   * Displays a warning toast notification.
   *
   * @param message - Human-readable warning text
   */
  showWarning(message: string): void {
    this.enqueue('warning', message);
  }

  /**
   * Displays an informational toast notification.
   *
   * @param message - Human-readable informational text
   */
  showInfo(message: string): void {
    this.enqueue('info', message);
  }

  /**
   * Dismisses an active toast notification by its identifier.
   *
   * @param id - Unique toast identifier
   */
  dismiss(id: number): void {
    this._toasts.update((items) => items.filter((item) => item.id !== id));
  }

  private enqueue(severity: ToastSeverity, message: string): void {
    const id = this.nextId++;
    this._toasts.update((items) => [...items, { id, severity, message }]);
    setTimeout(() => this.dismiss(id), 4500);
  }
}
