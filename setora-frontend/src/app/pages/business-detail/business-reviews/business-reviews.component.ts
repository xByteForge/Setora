import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, input, output } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideStar } from '@lucide/angular';

import { ReviewCardComponent } from '../review-card/review-card.component';
import { ReviewFormComponent } from '../review-form/review-form.component';
import { AuthService } from '../../../core/services/auth.service';
import { AuthPromptService } from '../../../core/services/auth-prompt.service';
import {
  ReviewSummary,
  Review,
  ReviewableBooking,
  NewReview,
} from '../../../core/ui-models/business-detail-view.model';

type Stars = 1 | 2 | 3 | 4 | 5;

const STAR_LEVELS: Stars[] = [5, 4, 3, 2, 1];
const STAR_SLOTS = [1, 2, 3, 4, 5];

@Component({
  selector: 'app-business-reviews',
  standalone: true,
  imports: [TranslocoModule, DecimalPipe, LucideStar, ReviewCardComponent, ReviewFormComponent],
  templateUrl: './business-reviews.component.html',
  styleUrl: './business-reviews.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessReviewsComponent {
  readonly auth = inject(AuthService);
  private readonly authPrompt = inject(AuthPromptService);

  readonly summary = input<ReviewSummary | null>(null);
  readonly reviews = input<Review[]>([]);
  readonly bookings = input<ReviewableBooking[]>([]);
  readonly hasMore = input(false);
  readonly loadingMore = input(false);
  readonly currentUserId = input<number | null>(null);
  readonly deletingReviewId = input<number | null>(null);

  readonly submitReview = output<NewReview>();
  readonly deleteReview = output<Review>();
  readonly loadMore = output<void>();

  readonly levels = STAR_LEVELS;
  readonly slots = STAR_SLOTS;

  count(s: ReviewSummary, n: Stars): number {
    return s.distribution[n] ?? 0;
  }

  percent(s: ReviewSummary, n: Stars): number {
    return s.total === 0 ? 0 : (this.count(s, n) / s.total) * 100;
  }

  roundedAverage(s: ReviewSummary): number {
    return Math.round(s.average);
  }

  requestLoginToReview(): void {
    this.authPrompt.require('AUTH_PROMPT.REASON.REVIEW');
  }
}
