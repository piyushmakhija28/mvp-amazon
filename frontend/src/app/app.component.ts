import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterOutlet } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { filter } from 'rxjs';
import { FooterComponent } from './components/user/footer/footer.component';
import { NavbarComponent } from './components/user/navbar/navbar.component';
import { ToastContainerComponent } from './components/user/toast-container/toast-container.component';

/**
 * Root application shell hosting the sticky header, routed content, footer, and toast notifications.
 */
@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, NavbarComponent, FooterComponent, ToastContainerComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AppComponent {
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly isAdminRoute = signal(this.router.url.startsWith('/admin'));
  protected readonly minimalChrome = signal(false);

  constructor() {
    this.router.events.pipe(
      filter((event): event is NavigationEnd => event instanceof NavigationEnd),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe((event) => {
      this.isAdminRoute.set(event.urlAfterRedirects.startsWith('/admin'));
      let route = this.router.routerState.snapshot.root;
      while (route.firstChild) route = route.firstChild;
      this.minimalChrome.set(route.data['minimalChrome'] === true);
    });
  }
}
