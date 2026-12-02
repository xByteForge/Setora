import { ChangeDetectionStrategy, Component, inject, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideStar } from '@lucide/angular';
import { NewReview } from '../../../core/ui-models/business-detail-view.model';


const STAR_SLOTS = [1, 2, 3, 4, 5];

@Component({
  selector: 'app-review-form',
  standalone: true,
  imports: [ReactiveFormsModule, TranslocoModule, LucideStar],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="form" [formGroup]="form" (ngSubmit)="submit()" novalidate>
      <h3>{{ 'BUSINESS_DETAIL.LEAVE_REVIEW' | transloco }}</h3>

      <div class="stars" role="radiogroup" [attr.aria-label]="'BUSINESS_DETAIL.RATING' | transloco">
        @for (n of slots; track n) {
          <div class="star-cell">
            <button
              type="button"
              role="radio"
              class="star"
              [class.is-on]="n <= rating()"
              [attr.aria-checked]="n === rating()"
              [attr.aria-label]="n + ' / 5'"
              (click)="setRating(n)"
            >
              <svg lucideStar [size]="22" aria-hidden="true"></svg>
            </button>
            <span class="num">{{ n }}</span>
          </div>
        }
      </div>
      @if (ratingError()) {
        <p class="error" role="alert">{{ 'BUSINESS_DETAIL.RATING_REQUIRED' | transloco }}</p>
      }

      <textarea
        formControlName="comment"
        rows="4"
        maxlength="1000"
        [placeholder]="'BUSINESS_DETAIL.COMMENT_PLACEHOLDER' | transloco"
      ></textarea>

      <button type="submit" class="submit" [disabled]="saving()">
        {{ 'BUSINESS_DETAIL.SUBMIT_REVIEW' | transloco }}
      </button>
    </form>
  `,
  styles: [`
    .form { display: flex; flex-direction: column; gap: 12px; padding: 20px; border: 1px solid var(--border-color); border-radius: 12px; background: var(--paper); }
    h3 { margin: 0; font-size: 18px; }
    .stars { display: flex; gap: 8px; }
    .star-cell { display: flex; flex-direction: column; align-items: center; gap: 4px; }
    .star {
      width: 44px; height: 44px; display: grid; place-items: center;
      border: 1px solid var(--control-border); border-radius: 8px;
      background: var(--paper); color: var(--ink); cursor: pointer;
    }
    .star:focus-visible { outline: 2px solid var(--focus); outline-offset: 2px; }
    .star.is-on { background: var(--brand-mint); border-color: var(--brand-mint); color: #052e27; }
    .star.is-on svg { fill: currentColor; }
    .num { font-size: 12px; color: var(--text-secondary); }
    textarea { padding: 12px; border: 1px solid var(--control-border); border-radius: 8px; background: var(--paper); color: var(--ink); font: inherit; resize: vertical; }
    .submit {
  align-self: flex-start;
  height: 40px;
  padding: 0 20px;
  border: 0;
  border-radius: 8px;
  background: var(--brand-mint);
  color: #052e27;
  font: inherit;
  font-weight: 700;
  cursor: pointer;
  transition:
    background-color 160ms cubic-bezier(0.2, 0, 0, 1),
    transform 120ms cubic-bezier(0.2, 0, 0, 1),
    box-shadow 160ms cubic-bezier(0.2, 0, 0, 1);
}
.submit:hover:not(:disabled) {
  background: var(--brand-mint-hover);
  transform: translateY(-1px);
  box-shadow: 0 6px 16px rgb(67 205 182 / 0.35);
}
.submit:active:not(:disabled) {
  transform: translateY(0) scale(0.97);
  box-shadow: none;
}
.submit:focus-visible {
  outline: 2px solid var(--focus);
  outline-offset: 2px;
}
.submit:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
@media (prefers-reduced-motion: reduce) {
  .submit {
    transition: none;
  }
}
    .error { margin: 0; color: var(--status-cancelled); font-size: 13px; }
  `],
})
export class ReviewFormComponent {
  private readonly fb = inject(FormBuilder);
  readonly submitReview = output<NewReview>();

  readonly slots = STAR_SLOTS;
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