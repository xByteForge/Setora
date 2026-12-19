import {
  ChangeDetectionStrategy,
  Component,
  computed,
  HostListener,
  inject,
  input,
  output,
} from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { BusinessExpense } from '../../../core/models/financials.model';
import { LanguageService } from '../../../core/services/language.service';

@Component({
  selector: 'app-delete-expense-dialog',
  standalone: true,
  imports: [TranslocoModule],
  templateUrl: './delete-expense-dialog.component.html',
  styleUrl: './delete-expense-dialog.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DeleteExpenseDialogComponent {
  private readonly language = inject(LanguageService);

  readonly expense = input.required<BusinessExpense>();
  readonly businessName = input('');

  readonly closed = output<void>();
  readonly confirmed = output<void>();

  private readonly locale = computed(() =>
    this.language.currentLang() === 'ro' ? 'ro-RO' : 'en-GB',
  );

  readonly formattedDate = computed(() => {
    const raw = this.expense().date;
    const parts = raw.split('-').map(Number);
    if (parts.length !== 3 || parts.some((n) => !Number.isFinite(n))) {
      return raw;
    }
    const date = new Date(parts[0], parts[1] - 1, parts[2]);
    return new Intl.DateTimeFormat(this.locale(), {
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      year: 'numeric',
    }).format(date);
  });

  readonly formattedAmount = computed(() => {
    const formatted = new Intl.NumberFormat(this.locale(), {
      maximumFractionDigits: 0,
    }).format(Math.round(this.expense().amount));
    return `${formatted} RON`;
  });

  close(): void {
    this.closed.emit();
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    this.close();
  }
}
