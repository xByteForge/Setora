import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideStar, LucideTrash, LucideTrash2 } from '@lucide/angular';
import { Review } from '../../../core/ui-models/business-detail-view.model';

const STAR_SLOTS = [1, 2, 3, 4, 5];

@Component({
  selector: 'app-review-card',
  standalone: true,
  imports: [TranslocoModule, DatePipe, LucideStar, LucideTrash2, LucideTrash],
  templateUrl: './review-card.component.html',
  styleUrl: './review-card.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReviewCardComponent {
  readonly review = input.required<Review>();
  readonly canDelete = input(false);
  readonly deleting = input(false);
  readonly deleteReview = output<Review>();
  readonly slots = STAR_SLOTS;

  readonly filled = computed(() => Math.min(5, Math.max(0, this.review().rating ?? 0)));

  readonly initials = computed(() =>
    this.review()
      .authorName.split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((w) => w[0].toUpperCase())
      .join(''),
  );
}
