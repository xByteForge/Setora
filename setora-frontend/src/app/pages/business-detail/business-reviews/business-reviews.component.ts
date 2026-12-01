import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { TranslocoModule } from '@ngneat/transloco';

import { ReviewCardComponent } from '../review-card/review-card.component';
import { ReviewFormComponent } from '../review-form/review-form.component';
import { ReviewSummary, Review, NewReview } from '../../../core/ui-models/business-detail-view.model';

type Stars = 1 | 2 | 3 | 4 | 5;

const STAR_LEVELS: Stars[] = [5, 4, 3, 2, 1];

@Component({
  selector: 'app-business-reviews',
  standalone: true,
  imports: [TranslocoModule, DecimalPipe, ReviewCardComponent, ReviewFormComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="section">
      <h2>{{ 'BUSINESS_DETAIL.REVIEWS' | transloco }}</h2>

      @if (summary(); as s) {
        <div class="summary">
          <div>
            <strong class="avg">{{ s.average | number: '1.1-1' }}</strong>
            <span> / 5</span>
            <p class="sub">{{ 'BUSINESS_DETAIL.REVIEWS_COUNT' | transloco: { count: s.total } }}</p>
          </div>
          <ul class="dist">
            @for (n of levels; track n) {
              <li>
                <span>{{ n }}★</span>
                <span class="bar"><span [style.width.%]="percent(s, n)"></span></span>
                <span>{{ count(s, n) }}</span>
              </li>
            }
          </ul>
        </div>
      }

      @if (reviews().length === 0) {
        <p class="sub">{{ 'BUSINESS_DETAIL.NO_REVIEWS' | transloco }}</p>
      }

      <div class="list">
        @for (r of reviews(); track r.id) {
          <app-review-card [review]="r" />
        }
      </div>

      <app-review-form (submitReview)="submitReview.emit($event)" />
    </section>
  `,
  styles: [`
    .section { display: flex; flex-direction: column; gap: 16px; }
    h2 { margin: 0; font-size: 24px; }
    .sub { margin: 4px 0 0; color: var(--text-secondary); }
    .summary { display: flex; flex-wrap: wrap; gap: 24px; padding: 20px; border: 1px solid var(--border-color); border-radius: 12px; background: var(--paper); }
    .avg { font-size: 40px; }
    .dist { list-style: none; margin: 0; padding: 0; flex: 1; min-width: 200px; display: flex; flex-direction: column; gap: 6px; }
    .dist li { display: grid; grid-template-columns: 40px 1fr 32px; gap: 8px; align-items: center; font-size: 13px; }
    .bar { height: 6px; border-radius: 999px; background: var(--border-color); overflow: hidden; }
    .bar > span { display: block; height: 100%; background: var(--brand-mint); }
    .list { display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 16px; }
  `],
})
export class BusinessReviewsComponent {
  readonly summary = input<ReviewSummary | null>(null);
  readonly reviews = input<Review[]>([]);
  readonly submitReview = output<NewReview>();

  readonly levels = STAR_LEVELS;

  count(s: ReviewSummary, n: Stars): number {
    return s.distribution[n] ?? 0;
  }

  percent(s: ReviewSummary, n: Stars): number {
    return s.total === 0 ? 0 : (this.count(s, n) / s.total) * 100;
  }
}