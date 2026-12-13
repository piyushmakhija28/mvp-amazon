import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import type { OrderDto, PaymentStatus } from '../../../dto/shared';
import { buildOrderTimeline } from './order-timeline.utils';

@Component({
  selector: 'app-order-timeline',
  standalone: true,
  imports: [DatePipe],
  template: `
    <section aria-labelledby="timeline-heading">
      <h3 id="timeline-heading">Order progress</h3>
      <ol>
        @for (step of timeline(order(), paymentStatus()); track step.label) {
          <li [class.complete]="step.completed">
            <span class="marker" aria-hidden="true"></span>
            <span><strong>{{ step.label }}</strong>
              @if (step.date) { <time [attr.datetime]="step.date">{{ step.date | date: 'medium' }}</time> }
              @if (!step.completed) { <span class="pending">{{ step.label === 'Paid' ? 'Not recorded' : 'Pending' }}</span> }
            </span>
          </li>
        }
      </ol>
      @if (order().shippingCarrier || order().trackingNumber || safeTrackingUrl()) {
        <div class="tracking">
          @if (order().shippingCarrier) { <p>Carrier: {{ order().shippingCarrier }}</p> }
          @if (order().trackingNumber) { <p>Tracking number: {{ order().trackingNumber }}</p> }
          @if (safeTrackingUrl(); as url) {
            <a [href]="url" target="_blank" rel="noopener noreferrer">Track shipment</a>
          }
        </div>
      }
    </section>
  `,
  styleUrl: './order-timeline.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush
})
export class OrderTimelineComponent {
  readonly order = input.required<OrderDto>();
  readonly paymentStatus = input<PaymentStatus>();
  protected readonly timeline = buildOrderTimeline;

  protected safeTrackingUrl(): string | null {
    const url = this.order().trackingUrl;
    return url?.startsWith('https://') ? url : null;
  }
}
