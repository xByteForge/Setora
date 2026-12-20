import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { TranslocoModule } from '@ngneat/transloco';
import { LucidePlus, LucideRefreshCw, LucideTrash2 } from '@lucide/angular';
import { catchError, of, switchMap } from 'rxjs';
import { ModalComponent } from '../../core/layout/modal/modal.component';
import {
  BreakdownRow,
  BusinessExpense,
  EXPENSE_CATEGORIES,
  ExpenseCategory,
  FinancialAppointmentDto,
  FinancialPeriod,
  KpiDelta,
} from '../../core/models/financials.model';
import { FinancialsService } from '../../core/services/financials.service';
import { LanguageService } from '../../core/services/language.service';
import { ToastService } from '../../core/services/toast.service';
import { BusinessListItem } from '../../core/ui-models/business-list-item.model';
import { DeleteExpenseDialogComponent } from './delete-expense-dialog/delete-expense-dialog.component';
import { FinancialPerformanceChartComponent } from './financial-performance-chart/financial-performance-chart.component';

type BreakdownTab = 'services' | 'employees' | 'payments';

interface PeriodOption {
  value: FinancialPeriod;
  labelKey: string;
}

const PERIOD_OPTIONS: readonly PeriodOption[] = [
  { value: '30d', labelKey: 'FINANCIALS.PERIODS.LAST_30_DAYS' },
  { value: '3m', labelKey: 'FINANCIALS.PERIODS.LAST_3_MONTHS' },
  { value: '6m', labelKey: 'FINANCIALS.PERIODS.LAST_6_MONTHS' },
  { value: '12m', labelKey: 'FINANCIALS.PERIODS.LAST_12_MONTHS' },
];

function todayIso(): string {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

@Component({
  selector: 'app-financials',
  standalone: true,
  imports: [
    RouterLink,
    ReactiveFormsModule,
    TranslocoModule,
    LucidePlus,
    LucideRefreshCw,
    LucideTrash2,
    ModalComponent,
    DeleteExpenseDialogComponent,
    FinancialPerformanceChartComponent,
  ],
  templateUrl: './financials.component.html',
  styleUrl: './financials.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FinancialsComponent {
  private readonly financials = inject(FinancialsService);
  private readonly language = inject(LanguageService);
  private readonly toast = inject(ToastService);
  private readonly fb = inject(FormBuilder);

  readonly periodOptions = PERIOD_OPTIONS;
  readonly expenseCategories = EXPENSE_CATEGORIES;

  readonly businesses = signal<BusinessListItem[]>([]);
  readonly appointments = signal<FinancialAppointmentDto[]>([]);
  readonly selectedBusinessId = signal<'all' | number>('all');
  readonly period = signal<FinancialPeriod>('6m');
  readonly breakdownTab = signal<BreakdownTab>('services');
  readonly includeDemoData = signal(true);

  readonly loadingBusinesses = signal(true);
  readonly loadingData = signal(false);
  readonly error = signal(false);

  readonly expenseModalOpen = signal(false);
  readonly pendingDeleteExpense = signal<BusinessExpense | null>(null);
  private readonly refreshTick = signal(0);

  readonly expenseForm = this.fb.nonNullable.group({
    businessId: [0, [Validators.required, Validators.min(1)]],
    category: ['SUPPLIES' as ExpenseCategory, [Validators.required]],
    amount: [null as number | null, [Validators.required, Validators.min(1)]],
    date: [todayIso(), [Validators.required]],
    description: ['', [Validators.maxLength(120)]],
  });

  private readonly locale = computed(() =>
    this.language.currentLang() === 'ro' ? 'ro-RO' : 'en-US',
  );

  readonly businessNameMap = computed(() => {
    const map = new Map<number, string>();
    for (const b of this.businesses()) {
      map.set(b.id, b.name);
    }
    return map;
  });

  readonly activeBusinessIds = computed<number[]>(() => {
    const selected = this.selectedBusinessId();
    if (selected === 'all') {
      return this.businesses().map((b) => b.id);
    }
    return [selected];
  });

  readonly mockAppointments = computed<FinancialAppointmentDto[]>(() => {
    const ids = this.businesses().map((b) => b.id);
    if (ids.length === 0) return [];
    return this.financials.generateMockAppointments(ids);
  });

  readonly effectiveAppointments = computed<FinancialAppointmentDto[]>(() =>
    this.includeDemoData()
      ? [...this.appointments(), ...this.mockAppointments()]
      : this.appointments(),
  );

  readonly mockExpenses = computed<BusinessExpense[]>(() => {
    const ids = this.businesses().map((b) => b.id);
    if (ids.length === 0) return [];
    // Subscribe to dismissedMockIds so deleting a mock expense updates immediately
    this.financials.dismissedMockIds();
    return this.financials.generateMockExpenses(ids, this.effectiveAppointments());
  });

  readonly effectiveExpenses = computed<BusinessExpense[]>(() =>
    this.includeDemoData()
      ? [...this.financials.userExpenses(), ...this.mockExpenses()]
      : this.financials.userExpenses(),
  );

  readonly dashboard = computed(() => {
    const ids = new Set(this.activeBusinessIds());
    return this.financials.buildDashboard(
      this.effectiveAppointments(),
      this.effectiveExpenses(),
      ids,
      this.period(),
    );
  });

  readonly activeBreakdownRows = computed<BreakdownRow[]>(() => {
    const data = this.dashboard();
    switch (this.breakdownTab()) {
      case 'services':
        return data.topServices;
      case 'employees':
        return data.topEmployees;
      case 'payments':
        return data.paymentMethods;
    }
  });

  readonly isLoading = computed(() => this.loadingBusinesses() || this.loadingData());

  readonly chartGranularity = computed<'month' | 'week'>(() =>
    this.period() === '30d' ? 'week' : 'month',
  );

  constructor() {
    effect((onCleanup) => {
      const currentPeriod = this.period();
      this.refreshTick();

      this.loadingBusinesses.set(this.businesses().length === 0);
      this.loadingData.set(true);
      this.error.set(false);

      const sub = this.financials
        .getOwnedBusinesses()
        .pipe(
          switchMap((owned) => {
            this.businesses.set(owned);
            this.loadingBusinesses.set(false);

            const selected = this.selectedBusinessId();
            if (owned.length === 1) {
              this.selectedBusinessId.set(owned[0].id);
            } else if (selected !== 'all' && !owned.some((b) => b.id === selected)) {
              this.selectedBusinessId.set('all');
            }

            if (owned.length === 0) {
              return of([] as FinancialAppointmentDto[]);
            }

            const ids = owned.map((b) => b.id);
            return this.financials.loadAppointmentsForBusinesses(ids, currentPeriod);
          }),
          catchError(() => {
            this.error.set(true);
            this.loadingBusinesses.set(false);
            this.loadingData.set(false);
            return of(null);
          }),
        )
        .subscribe((appts) => {
          if (appts === null) return;
          this.appointments.set(appts);
          this.loadingData.set(false);
        });

      onCleanup(() => sub.unsubscribe());
    });
  }

  onBusinessSelect(event: Event): void {
    const target = event.target as HTMLSelectElement | null;
    if (!target) return;
    const rawValue = target.value;
    if (rawValue === 'all') {
      this.selectedBusinessId.set('all');
      return;
    }
    const id = Number(rawValue);
    if (Number.isFinite(id) && id > 0) {
      this.selectedBusinessId.set(id);
    }
  }

  setPeriod(period: FinancialPeriod): void {
    if (this.period() === period) return;
    this.period.set(period);
  }

  setBreakdownTab(tab: BreakdownTab): void {
    this.breakdownTab.set(tab);
  }

  toggleDemoData(): void {
    this.includeDemoData.update((v) => !v);
  }

  refresh(): void {
    this.refreshTick.update((v) => v + 1);
  }

  openExpenseModal(): void {
    const owned = this.businesses();
    if (owned.length === 0) return;

    const selected = this.selectedBusinessId();
    const defaultBusinessId = selected === 'all' ? owned[0].id : selected;

    this.expenseForm.reset({
      businessId: defaultBusinessId,
      category: 'SUPPLIES',
      amount: null,
      date: todayIso(),
      description: '',
    });
    this.expenseModalOpen.set(true);
  }

  closeExpenseModal(): void {
    this.expenseModalOpen.set(false);
  }

  submitExpense(): void {
    if (this.expenseForm.invalid) {
      this.expenseForm.markAllAsTouched();
      return;
    }

    const raw = this.expenseForm.getRawValue();
    if (raw.amount === null || raw.amount <= 0) {
      return;
    }

    this.financials.addExpense({
      businessId: Number(raw.businessId),
      category: raw.category,
      amount: Number(raw.amount),
      date: raw.date,
      description: raw.description,
    });

    this.expenseModalOpen.set(false);
    this.toast.show('FINANCIALS.EXPENSES.ADDED_TOAST');
  }

  requestDeleteExpense(expense: BusinessExpense): void {
    this.pendingDeleteExpense.set(expense);
  }

  cancelDeleteExpense(): void {
    this.pendingDeleteExpense.set(null);
  }

  confirmDeleteExpense(): void {
    const target = this.pendingDeleteExpense();
    if (!target) return;
    this.financials.deleteExpense(target);
    this.pendingDeleteExpense.set(null);
    this.toast.show('FINANCIALS.EXPENSES.DELETED_TOAST', 'danger');
  }

  businessNameOf(businessId: number): string {
    return this.businessNameMap().get(businessId) ?? '';
  }

  paymentMethodKey(method: string): string {
    switch (method) {
      case 'ONLINE':
        return 'APPOINTMENTS.DETAILS.PAYMENT.METHOD.ONLINE';
      case 'FREE':
        return 'APPOINTMENTS.DETAILS.PAYMENT.METHOD.FREE';
      case 'PHYSICAL_OR_ONLINE':
        return 'APPOINTMENTS.DETAILS.PAYMENT.METHOD.PHYSICAL_OR_ONLINE';
      default:
        return 'APPOINTMENTS.DETAILS.PAYMENT.METHOD.PHYSICAL';
    }
  }

  formatCurrency(value: number): string {
    const formatted = new Intl.NumberFormat(this.locale(), {
      maximumFractionDigits: 0,
    }).format(Math.round(value));
    return `${formatted} RON`;
  }

  formatPercent(value: number): string {
    return `${new Intl.NumberFormat(this.locale(), {
      minimumFractionDigits: 1,
      maximumFractionDigits: 1,
    }).format(value)}%`;
  }

  formatShortDate(isoDate: string): string {
    const parts = isoDate.split('-').map(Number);
    if (parts.length !== 3 || parts.some((n) => !Number.isFinite(n))) {
      return isoDate;
    }
    const date = new Date(parts[0], parts[1] - 1, parts[2]);
    return new Intl.DateTimeFormat(this.locale(), {
      day: 'numeric',
      month: 'short',
      year: 'numeric',
    }).format(date);
  }

  deltaArrow(delta: KpiDelta): string {
    if (delta.direction === 'up') return '↑';
    if (delta.direction === 'down') return '↓';
    return '→';
  }
}
