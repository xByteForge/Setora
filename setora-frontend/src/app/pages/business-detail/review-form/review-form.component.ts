import { ChangeDetectionStrategy, Component, computed, inject, output, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideStar } from '@lucide/angular';
import { NewReview } from '../../../core/ui-models/business-detail-view.model';

const STAR_SLOTS = [1, 2, 3, 4, 5];
const MAX_COMMENT_LENGTH = 1000;

@Component({
  selector: 'app-review-form',
  standalone: true,
  imports: [ReactiveFormsModule, TranslocoModule, LucideStar],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './review-form.component.html',
  styleUrl: './review-form.component.css',
})
export class ReviewFormComponent {
  private readonly fb = inject(FormBuilder);
  readonly submitReview = output<NewReview>();

  readonly slots = STAR_SLOTS;
  readonly maxLength = MAX_COMMENT_LENGTH;
  readonly rating = signal(0);
  readonly ratingError = signal(false);

  readonly form = this.fb.nonNullable.group({
    comment: ['', [Validators.required, Validators.maxLength(MAX_COMMENT_LENGTH)]],
  });

  /** Textul fără spații de la margini, sincronizat cu formularul. */
  private readonly comment = toSignal(this.form.controls.comment.valueChanges, {
    initialValue: '',
  });

  readonly length = computed(() => (this.comment() ?? '').length);
  readonly canSubmit = computed(
    () => this.rating() > 0 && (this.comment() ?? '').trim().length > 0,
  );

  setRating(n: number): void {
    this.rating.set(n);
    this.ratingError.set(false);
  }

  submit(): void {
    this.form.markAllAsTouched();
    if (this.rating() === 0) this.ratingError.set(true);
    if (!this.canSubmit()) return;

    this.submitReview.emit({
      rating: this.rating(),
      comment: this.form.getRawValue().comment.trim(),
    });
    this.form.reset();
    this.rating.set(0);
  }
}