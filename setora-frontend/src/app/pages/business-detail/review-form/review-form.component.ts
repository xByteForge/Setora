import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideStar } from '@lucide/angular';
import { ReviewableBooking, NewReview } from '../../../core/ui-models/business-detail-view.model';


const STAR_SLOTS = [1, 2, 3, 4, 5];
const MAX_COMMENT_LENGTH = 1000;

@Component({
  selector: 'app-review-form',
  standalone: true,
  imports: [ReactiveFormsModule, TranslocoModule, LucideStar, DatePipe],
  templateUrl: './review-form.component.html',
  styleUrl: './review-form.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReviewFormComponent {
  private readonly fb = inject(FormBuilder);

  /** Programările finalizate, fără recenzie, din care userul alege la ce se referă. */
  readonly bookings = input<ReviewableBooking[]>([]);
  readonly submitReview = output<NewReview>();

  readonly slots = STAR_SLOTS;
  readonly maxLength = MAX_COMMENT_LENGTH;
  readonly rating = signal(0);
  readonly ratingError = signal(false);

  readonly form = this.fb.nonNullable.group({
    appointmentId: [0],
    comment: ['', [Validators.required, Validators.maxLength(MAX_COMMENT_LENGTH)]],
  });

  private readonly appointmentId = toSignal(this.form.controls.appointmentId.valueChanges, {
    initialValue: 0,
  });
  private readonly comment = toSignal(this.form.controls.comment.valueChanges, {
    initialValue: '',
  });

  readonly length = computed(() => this.comment().length);
  readonly canSubmit = computed(
    () =>
      this.rating() > 0 && this.appointmentId() > 0 && this.comment().trim().length > 0,
  );

  setRating(n: number): void {
    this.rating.set(n);
    this.ratingError.set(false);
  }

  submit(): void {
    this.form.markAllAsTouched();
    if (this.rating() === 0) this.ratingError.set(true);
    if (!this.canSubmit()) return;

    const v = this.form.getRawValue();
    this.submitReview.emit({
      appointmentId: v.appointmentId,
      rating: this.rating(),
      comment: v.comment.trim(),
    });
    this.form.reset();
    this.rating.set(0);
  }
}