import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import type { ProductDto } from '../../../dto/shared';
import { IconComponent } from '../../shared/icon/icon.component';

@Component({
  selector: 'app-product-gallery',
  standalone: true,
  imports: [IconComponent],
  templateUrl: './product-gallery.component.html',
  styleUrl: './product-gallery.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class ProductGalleryComponent {
  readonly product = input.required<ProductDto>();
  readonly images = input.required<readonly string[]>();
  readonly activeImage = input.required<string>();
  readonly failedImages = input.required<ReadonlySet<string>>();
  readonly inStock = input.required<boolean>();
  readonly imageSelected = output<string>();
  readonly imageFailed = output<string>();

  protected imageIsAvailable(url: string | null | undefined): url is string {
    return Boolean(url && !this.failedImages().has(url));
  }
}
