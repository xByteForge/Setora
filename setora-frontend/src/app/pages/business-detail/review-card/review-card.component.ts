import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { TranslocoModule, TranslocoService } from '@ngneat/transloco';
import { LucideLanguages, LucideStar, LucideTrash } from '@lucide/angular';
import { finalize } from 'rxjs';
import { ReviewApi } from '../../../core/api/review.api';
import { Review, ReviewTranslation } from '../../../core/ui-models/business-detail-view.model';

const STAR_SLOTS = [1, 2, 3, 4, 5];

@Component({
  selector: 'app-review-card',
  standalone: true,
  imports: [TranslocoModule, DatePipe, LucideStar, LucideTrash, LucideLanguages],
  templateUrl: './review-card.component.html',
  styleUrl: './review-card.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReviewCardComponent {
  private readonly reviewApi = inject(ReviewApi);
  private readonly transloco = inject(TranslocoService);
  private readonly destroyRef = inject(DestroyRef);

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

  private readonly activeLang = toSignal(this.transloco.langChanges$, {
    initialValue: this.transloco.getActiveLang(),
  });

  // translations already fetched, per target language, so switching back and forth costs nothing
  private readonly translations = signal<Record<string, ReviewTranslation>>({});
  private readonly showTranslation = signal(false);
  readonly translating = signal(false);
  readonly translationFailed = signal(false);

  private readonly currentTranslation = computed(
    () => this.translations()[this.activeLang()] ?? null,
  );

  readonly alreadyInLanguage = computed(() => this.currentTranslation()?.translated === false);

  readonly displayedTranslation = computed(() => {
    const translation = this.currentTranslation();
    return this.showTranslation() && translation?.translated ? translation : null;
  });

  readonly displayedComment = computed(
    () => this.displayedTranslation()?.content ?? this.review().comment,
  );

  readonly sourceLanguageKey = computed(() => {
    const source = this.displayedTranslation()?.sourceLanguage;
    return source ? `BUSINESS_DETAIL.LANGUAGE_NAME_${source.toUpperCase()}` : null;
  });

  toggleTranslation(): void {
    if (this.displayedTranslation()) {
      this.showTranslation.set(false);
      return;
    }

    this.translationFailed.set(false);
    const lang = this.activeLang();
    if (this.translations()[lang]) {
      this.showTranslation.set(true);
      return;
    }

    this.translating.set(true);
    this.reviewApi
      .translate(this.review().id, lang)
      .pipe(
        finalize(() => this.translating.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (translation) => {
          this.translations.update((all) => ({ ...all, [lang]: translation }));
          this.showTranslation.set(true);
        },
        error: () => this.translationFailed.set(true),
      });
  }
}
