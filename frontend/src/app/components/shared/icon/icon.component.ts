import {
  ChangeDetectionStrategy,
  Component,
  input,
  numberAttribute,
} from '@angular/core';

export type IconName =
  | 'search'
  | 'bag'
  | 'heart'
  | 'user'
  | 'chevron-down'
  | 'chevron-right'
  | 'chevron-left'
  | 'arrow-right'
  | 'check'
  | 'x'
  | 'filter'
  | 'star'
  | 'package'
  | 'receipt'
  | 'tag'
  | 'undo'
  | 'message'
  | 'users'
  | 'layout-dashboard'
  | 'layers'
  | 'plus'
  | 'more-horizontal'
  | 'refresh'
  | 'external-link'
  | 'alert'
  | 'box'
  | 'chevron'
  | 'close'
  | 'grid'
  | 'image'
  | 'menu'
  | 'minus'
  | 'arrow';

@Component({
  selector: 'app-icon',
  standalone: true,
  template: `
    <svg
      class="icon"
      [attr.width]="size()"
      [attr.height]="size()"
      [attr.fill]="filled() ? 'currentColor' : 'none'"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      stroke-width="1.75"
      stroke-linecap="round"
      stroke-linejoin="round"
      aria-hidden="true"
      focusable="false"
    >
      @switch (name()) {
        @case ('search') {
          <circle cx="10.75" cy="10.75" r="6.75" />
          <path d="m16 16 4.25 4.25" />
        }
        @case ('bag') {
          <path d="M5 8h14l-1.2 12H6.2L5 8Z" />
          <path d="M9 9V6a3 3 0 0 1 6 0v3" />
        }
        @case ('heart') {
          <path
            d="M20.4 8.6c0 4.1-8.4 10.1-8.4 10.1S3.6 12.7 3.6 8.6a4.1 4.1 0 0 1 7.3-2.5L12 7.5l1.1-1.4a4.1 4.1 0 0 1 7.3 2.5Z"
          />
        }
        @case ('user') {
          <circle cx="12" cy="8" r="3.5" />
          <path d="M4.5 20c.5-3.6 3.2-5.5 7.5-5.5s7 1.9 7.5 5.5" />
        }
        @case ('chevron-down') {
          <path d="m7 9 5 5 5-5" />
        }
        @case ('chevron-right') {
          <path d="m9 5 7 7-7 7" />
        }
        @case ('chevron-left') {
          <path d="m15 5-7 7 7 7" />
        }
        @case ('arrow-right') {
          <path d="M4.75 12h14.5M13 5.75 19.25 12 13 18.25" />
        }
        @case ('check') {
          <path d="m5 12.5 4.5 4.5L19 7" />
        }
        @case ('x') {
          <path d="m6 6 12 12M18 6 6 18" />
        }
        @case ('filter') {
          <path d="M4 6h16M7 12h10m-7 6h4" />
        }
        @case ('star') {
          <path
            d="m12 3 2.7 5.5 6.1.9-4.4 4.3 1 6.1-5.4-2.9-5.4 2.9 1-6.1-4.4-4.3 6.1-.9L12 3Z"
          />
        }
        @case ('package') {
          <path d="m12 3 8.25 4.5v9L12 21l-8.25-4.5v-9L12 3Z" />
          <path d="m3.75 7.5 8.25 4.75 8.25-4.75M12 12.25V21" />
        }
        @case ('receipt') {
          <path
            d="M5 3.5 7 5l2-1.5L11 5l2-1.5L15 5l2-1.5 2 1.5v17l-2-1.5-2 1.5-2-1.5-2 1.5-2-1.5L7 22l-2-1.5v-17Z"
          />
          <path d="M9 10h6M9 14h6" />
        }
        @case ('tag') {
          <path d="M20 13 13 20l-9-9V4h7l9 9Z" />
          <circle cx="8" cy="8" r="1" />
        }
        @case ('undo') {
          <path d="M9 14 4 9l5-5" />
          <path d="M4 9h10a6 6 0 0 1 0 12h-2" />
        }
        @case ('message') {
          <path
            d="M20 11.5a7.5 7.5 0 0 1-7.5 7.5H7l-3 2v-6a7.5 7.5 0 1 1 16-3.5Z"
          />
        }
        @case ('users') {
          <circle cx="9" cy="8" r="3" />
          <path
            d="M3.5 20c.4-3.1 2.2-4.8 5.5-4.8s5.1 1.7 5.5 4.8M16 5.5a3 3 0 0 1 0 5.8M17 15c2.2.4 3.4 2 3.6 4.5"
          />
        }
        @case ('layout-dashboard') {
          <rect x="3.5" y="3.5" width="7" height="7" rx="1" />
          <rect x="13.5" y="3.5" width="7" height="4" rx="1" />
          <rect x="13.5" y="10.5" width="7" height="10" rx="1" />
          <rect x="3.5" y="13.5" width="7" height="7" rx="1" />
        }
        @case ('layers') {
          <path d="m12 3 9 5-9 5-9-5 9-5Z" />
          <path d="m3 12 9 5 9-5M3 16l9 5 9-5" />
        }
        @case ('plus') {
          <path d="M12 5v14M5 12h14" />
        }
        @case ('more-horizontal') {
          <circle cx="5" cy="12" r="1" />
          <circle cx="12" cy="12" r="1" />
          <circle cx="19" cy="12" r="1" />
        }
        @case ('refresh') {
          <path d="M20 7v5h-5M4 17v-5h5" />
          <path d="M5.5 9a7 7 0 0 1 12-2L20 9M4 15l2.5 2a7 7 0 0 0 12-2" />
        }
        @case ('external-link') {
          <path d="M14 4h6v6M20 4l-9 9" />
          <path d="M18 13v6a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h6" />
        }
        @case ('alert') {
          <path
            d="M12 3 2.8 19a1.3 1.3 0 0 0 1.1 2h16.2a1.3 1.3 0 0 0 1.1-2L12 3Z"
          />
          <path d="M12 9v4m0 4h.01" />
        }
        @case ('image') {
          <rect x="3.5" y="4.5" width="17" height="15" rx="2" />
          <circle cx="9" cy="9.5" r="1.5" />
          <path d="m4.5 17 5-5 3.5 3 2.5-2 4 4" />
        }
        @case ('menu') {
          <path d="M4 7h16M4 12h16M4 17h16" />
        }
        @case ('minus') {
          <path d="M5 12h14" />
        }
        @case ('box') {
          <path d="m12 3 8.25 4.5v9L12 21l-8.25-4.5v-9L12 3Z" />
          <path d="m3.75 7.5 8.25 4.75 8.25-4.75M12 12.25V21" />
        }
        @case ('grid') {
          <rect x="4" y="4" width="6" height="6" rx="1" />
          <rect x="14" y="4" width="6" height="6" rx="1" />
          <rect x="4" y="14" width="6" height="6" rx="1" />
          <rect x="14" y="14" width="6" height="6" rx="1" />
        }
        @case ('chevron') {
          <path d="m7 9 5 5 5-5" />
        }
        @case ('close') {
          <path d="m6 6 12 12M18 6 6 18" />
        }
        @case ('arrow') {
          <path d="M4.75 12h14.5M13 5.75 19.25 12 13 18.25" />
        }
      }
    </svg>
  `,
  styles: [
    `
      .icon {
        display: inline-block;
        flex: 0 0 auto;
        vertical-align: middle;
      }
    `,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class IconComponent {
  readonly name = input.required<IconName>();
  readonly size = input<number, string | number>(20, {
    transform: numberAttribute,
  });
  readonly filled = input(false);
}
