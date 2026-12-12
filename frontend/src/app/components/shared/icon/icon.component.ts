import { ChangeDetectionStrategy, Component, input, numberAttribute } from '@angular/core';

export type IconName = 'arrow' | 'bag' | 'box' | 'chevron' | 'close' | 'filter' | 'grid' | 'heart' | 'image' | 'menu' | 'minus' | 'plus' | 'search' | 'star' | 'user';

@Component({
  selector: 'app-icon',
  standalone: true,
  template: `
    <svg class="icon" [attr.width]="size()" [attr.height]="size()" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">
      @switch (name()) {
        @case ('arrow') { <path d="M4.75 12h14.5M13 5.75 19.25 12 13 18.25" /> }
        @case ('bag') { <path d="M5 8h14l-1.2 12H6.2L5 8Z" /><path d="M9 9V6a3 3 0 0 1 6 0v3" /> }
        @case ('box') { <path d="m12 3 8.25 4.5v9L12 21l-8.25-4.5v-9L12 3Z" /><path d="m3.75 7.5 8.25 4.75 8.25-4.75M12 12.25V21" /> }
        @case ('chevron') { <path d="m7 9 5 5 5-5" /> }
        @case ('close') { <path d="m6 6 12 12M18 6 6 18" /> }
        @case ('filter') { <path d="M4 6h16M7 12h10m-7 6h4" /><circle cx="9" cy="6" r="1.5" fill="currentColor" stroke="none" /><circle cx="15" cy="12" r="1.5" fill="currentColor" stroke="none" /><circle cx="11" cy="18" r="1.5" fill="currentColor" stroke="none" /> }
        @case ('grid') { <rect x="4" y="4" width="6" height="6" rx="1" /><rect x="14" y="4" width="6" height="6" rx="1" /><rect x="4" y="14" width="6" height="6" rx="1" /><rect x="14" y="14" width="6" height="6" rx="1" /> }
        @case ('heart') { <path d="M20.4 8.6c0 4.1-8.4 10.1-8.4 10.1S3.6 12.7 3.6 8.6a4.1 4.1 0 0 1 7.3-2.5L12 7.5l1.1-1.4a4.1 4.1 0 0 1 7.3 2.5Z" /> }
        @case ('image') { <rect x="3.5" y="4.5" width="17" height="15" rx="2" /><circle cx="9" cy="9.5" r="1.5" /><path d="m4.5 17 5-5 3.5 3 2.5-2 4 4" /> }
        @case ('menu') { <path d="M4 7h16M4 12h16M4 17h16" /> }
        @case ('minus') { <path d="M5 12h14" /> }
        @case ('plus') { <path d="M12 5v14M5 12h14" /> }
        @case ('search') { <circle cx="10.75" cy="10.75" r="6.75" /><path d="m16 16 4.25 4.25" /> }
        @case ('star') { <path d="m12 3 2.7 5.5 6.1.9-4.4 4.3 1 6.1-5.4-2.9-5.4 2.9 1-6.1-4.4-4.3 6.1-.9L12 3Z" /> }
        @case ('user') { <circle cx="12" cy="8" r="3.5" /><path d="M4.5 20c.5-3.6 3.2-5.5 7.5-5.5s7 1.9 7.5 5.5" /> }
      }
    </svg>
  `,
  styles: [`.icon { display: inline-block; flex: 0 0 auto; vertical-align: middle; }`],
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class IconComponent {
  readonly name = input.required<IconName>();
  readonly size = input<number, string | number>(20, { transform: numberAttribute });
}
