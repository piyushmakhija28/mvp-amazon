import { ChangeDetectionStrategy, Component, ViewEncapsulation } from '@angular/core';

/** Loads shared admin section styling for extracted, standalone panels. */
@Component({
  selector: 'admin-section-styles',
  standalone: true,
  template: '',
  styleUrl: './admin-section-styles.component.scss',
  encapsulation: ViewEncapsulation.None,
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class AdminSectionStylesComponent {}
