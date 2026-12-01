import { ChangeDetectionStrategy, Component, inject, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslocoModule } from '@ngneat/transloco';
import { NewReview } from '../../../core/ui-models/business-detail-view.model';


@Component({
  selector: 'app-review-form',
  standalone: true,
  imports: [ReactiveFormsModule, TranslocoModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="form" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      <h3>{{ 'BUSINESS_DETAIL.LEAVE_REVIEW' | transloco }}</h3>

      <div class="stars" role="radiogroup" [attr.aria-label]="'BUSINESS_DETAIL.RATING' | transloco">
        @for (n of [1, 2, 3, 4, 5]; track n) {
          <button type="button" role="radio" class="star"
                  [class.is-on]="n <= rating()"
                  [attr.aria-checked]="n === rating()"
                  (click)="setRating(n)">{{ n }}</button>
        }
      </div>
      @if (ratingError()) {
        <p class="error" role="alert">{{ 'BUSINESS_DETAIL.RATING_REQUIRED' | transloco }}</p>
      }

      <textarea formControlName="comment" rows="4" maxlength="1000"
                [placeholder]="'BUSINESS_DETAIL.COMMENT_PLACEHOLDER' | transloco"></textarea>

      <button type="submit" class="submit" [disabled]="saving()">
        {{ 'BUSINESS_DETAIL.SUBMIT_REVIEW' | transloco }}
      </button>
    </form>
  `,
  styles: [`
    .form { display: flex; flex-direction: column; gap: 12px; padding: 20px; border: 1px solid var(--border-color); border-radius: 12px; background: var(--paper); }
    h3 { margin: 0; font-size: 18px; }
    .stars { display: flex; gap: 8px; }
    .star { width: 40px; height: 40px; border: 1px solid var(--control-border); border-radius: 8px; background: var(--paper); color: var(--ink); cursor: pointer; }
    .star.is-on { background: var(--brand-mint); border-color: var(--brand-mint); color: #052e27; }
    textarea { padding: 12px; border: 1px solid var(--control-border); border-radius: 8px; background: var(--paper); color: var(--ink); font: inherit; resize: vertical; }
    .submit { align-self: flex-start; height: 40px; padding: 0 20px; border: 0; border-radius: 8px; background: var(--brand-mint); color: #052e27; font-weight: 700; cursor: pointer; }
    .submit:disabled { opacity: 0.6; cursor: not-allowed; }
    .error { margin: 0; color: var(--status-cancelled); font-size: 13px; }
  `],
})
export class ReviewFormComponent {
  private readonly fb = inject(FormBuilder);
  readonly submitReview = output<NewReview>();

  readonly rating = signal(0);
  readonly ratingError = signal(false);
  readonly saving = signal(false);

  readonly form = this.fb.nonNullable.group({
    comment: ['', [Validators.required, Validators.maxLength(1000)]],
  });

  setRating(n: number): void {
    this.rating.set(n);
    this.ratingError.set(false);
  }

  submit(): void {
    this.form.markAllAsTouched();
    if (this.rating() === 0) this.ratingError.set(true);
    if (this.form.invalid || this.rating() === 0) return;

    this.submitReview.emit({
      rating: this.rating(),
      comment: this.form.getRawValue().comment.trim(),
    });
    this.form.reset();
    this.rating.set(0);
  }
}