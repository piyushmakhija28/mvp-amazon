import { Injectable, signal } from '@angular/core';

@Injectable()
export class AdminUiStateService {
  readonly collapsed = signal(false);
  readonly mobileOpen = signal(false);
  readonly userMenuOpen = signal(false);
}
