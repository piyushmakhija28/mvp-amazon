import { ChangeDetectionStrategy, Component, HostListener, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { AuthService } from '../../../services/user/auth.service';
import { IconComponent } from '../../shared/icon/icon.component';
import { AdminComponent } from '../dashboard/admin.component';
import { AdminUiStateService } from '../admin-ui-state.service';

@Component({
  selector: 'app-admin-shell',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, IconComponent, AdminComponent],
  providers: [AdminUiStateService],
  templateUrl: './admin-shell.component.html',
  styleUrl: './admin-shell.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AdminShellComponent {
  protected readonly ui = inject(AdminUiStateService);
  protected readonly auth = inject(AuthService);
  protected readonly router = inject(Router);

  @HostListener('document:keydown.escape')
  protected closeTransientUi(): void {
    this.ui.mobileOpen.set(false);
    this.ui.userMenuOpen.set(false);
  }

  protected toggleSidebar(): void {
    this.ui.collapsed.update((collapsed) => !collapsed);
  }

  protected toggleUserMenu(): void {
    this.ui.userMenuOpen.update((open) => !open);
  }

  protected get breadcrumbSection(): string {
    const segment = this.router.url.split('/').filter((part) => part.length > 0).at(-1);
    if (!segment || segment === 'admin') return 'Overview';
    return segment.replaceAll('-', ' ');
  }

  protected get isNestedRoute(): boolean {
    return this.router.url.split('?')[0].split('/').filter(Boolean).length > 2;
  }

  protected signOut(): void {
    this.auth.logout();
    void this.router.navigate(['/auth/login']);
  }
}
