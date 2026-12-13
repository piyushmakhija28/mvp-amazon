import { CommonModule } from '@angular/common';
import { AfterViewInit, ChangeDetectionStrategy, Component, ElementRef, ViewChild, inject, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../../services/user/auth.service';
import { CartService } from '../../../services/user/cart.service';
import { GuestCartService } from '../../../services/user/guest-cart.service';
import { IconComponent } from '../../shared/icon/icon.component';
import { SkeletonComponent } from '../../shared/ui-primitives.component';

export interface GuestCartPreview {
  readonly productId: number;
  readonly title: string;
  readonly imageUrl?: string;
  readonly price: number;
  readonly quantity: number;
  readonly stock: number;
  readonly lineTotal: number;
}

@Component({
  selector: 'app-cart-drawer',
  standalone: true,
  imports: [CommonModule, RouterLink, IconComponent, SkeletonComponent],
  templateUrl: './cart-drawer.component.html',
  styleUrl: './cart-drawer.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class CartDrawerComponent implements AfterViewInit {
  protected readonly authService = inject(AuthService);
  protected readonly cartService = inject(CartService);
  protected readonly guestCartService = inject(GuestCartService);
  readonly guestCartRows = input.required<readonly GuestCartPreview[]>();
  readonly guestCartLoading = input.required<boolean>();
  readonly guestCartSubtotal = input.required<number>();
  readonly guestFreeShippingRemaining = input.required<number>();
  readonly deliveryThreshold = input.required<number>();
  readonly cartLineQuantityLimit = input.required<number>();
  readonly closed = output<void>();
  readonly retry = output<void>();
  readonly authQuantity = output<{ id: number; quantity: number }>();
  readonly authRemove = output<number>();
  readonly guestQuantity = output<{ id: number; quantity: number }>();
  readonly checkout = output<void>();

  @ViewChild('cartClose') private cartCloseButton?: ElementRef<HTMLButtonElement>;

  ngAfterViewInit(): void {
    queueMicrotask(() => this.cartCloseButton?.nativeElement.focus());
  }
}
