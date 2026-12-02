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
  templateUrl: './review-card.component.html',
  styleUrl: './review-card.component.css',
})
export class ReviewCardComponent {
  readonly review = input.required<Review>();
  readonly slots = STAR_SLOTS;
}