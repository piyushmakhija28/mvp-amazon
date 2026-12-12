import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { IconComponent } from '../../shared/icon/icon.component';

/**
 * Displays a 5-star product rating with optional interactive selection for review forms.
 */
@Component({
  selector: 'app-star-rating',
  standalone: true,
  imports: [IconComponent],
  templateUrl: './star-rating.component.html',
  styleUrl: './star-rating.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class StarRatingComponent {
  /**
   * Average or selected rating value from 0 to 5.
   */
  readonly rating = input<number>(0);

  /**
   * Optional total number of customer reviews to display beside the stars.
   */
  readonly reviewCount = input<number | null>(null);

  /**
   * Enables clickable star buttons when used inside a review submission form.
   */
  readonly interactive = input<boolean>(false);

  /**
   * Emits the newly selected star value when interactive mode is enabled.
   */
  readonly ratingChange = output<number>();

  protected readonly stars: readonly number[] = [1, 2, 3, 4, 5];

  /**
   * Determines whether a star position should be rendered as filled.
   *
   * @param star - One-based star index (1 through 5)
   * @returns True if the star is filled
   */
  protected isFilled(star: number): boolean {
    return this.rating() >= star - 0.25;
  }

  /**
   * Emits a new rating selection when interactive mode is active.
   *
   * @param star - Selected star value from 1 to 5
   */
  protected selectStar(star: number): void {
    if (this.interactive()) {
      this.ratingChange.emit(star);
    }
  }
}
