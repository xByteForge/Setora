import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideStar } from '@lucide/angular';
import { Review } from '../../../core/ui-models/business-detail-view.model';


const STAR_SLOTS = [1, 2, 3, 4, 5];

@Component({
  selector: 'app-review-card',
  standalone: true,
  imports: [TranslocoModule, DatePipe, LucideStar],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <article class="card">
      <header>
        <div>
          <h3>{{ review().authorName }}</h3>
          <p class="user">{{ '@' + review().authorUsername }}</p>
        </div>
        <span class="stars" [attr.aria-label]="review().rating + ' / 5'">
          @for (n of slots; track n) {
            <svg lucideStar [size]="14" [class.is-on]="n <= review().rating" aria-hidden="true"></svg>
          }
        </span>
      </header>
      <p class="comment">{{ review().comment }}</p>
      <p class="meta">
        {{ review().createdAt | date: 'mediumDate' }}
        @if (review().serviceName) { · {{ review().serviceName }} }
        @if (review().employeeName) { · {{ review().employeeName }} }
      </p>
    </article>
  `,
  styles: [`
    .card { display: flex; flex-direction: column; gap: 10px; padding: 16px; border: 1px solid var(--border-color); border-radius: 12px; background: var(--paper); }
    header { display: flex; justify-content: space-between; gap: 8px; }
    h3 { margin: 0; font-size: 15px; }
    .user { margin: 2px 0 0; color: var(--text-secondary); font-size: 13px; }
    .stars { display: inline-flex; gap: 2px; color: var(--brand-mint); }
    .stars svg { color: var(--control-border); }
    .stars svg.is-on { fill: var(--brand-mint); color: var(--brand-mint); }
    .comment { margin: 0; font-size: 14px; }
    .meta { margin: 0; color: var(--text-secondary); font-size: 12px; }
  `],
})
export class ReviewCardComponent {
  readonly review = input.required<Review>();
  readonly slots = STAR_SLOTS;
}