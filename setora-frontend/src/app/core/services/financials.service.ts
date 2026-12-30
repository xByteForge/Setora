
import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, catchError, forkJoin, map, of, tap } from 'rxjs';
import { API_BASE_URL } from '../api/api.config';
import {
  BreakdownRow,
  BusinessExpense,
  CreateExpenseInput,
  EXPENSE_CATEGORIES,
  ExpenseCategory,
  ExpenseCategorySummary,
  ExpenseResponseDto,
  FinancialAppointmentDto,
  FinancialDashboardData,
  FinancialKpis,
  FinancialPeriod,
  FinancialTrendPoint,
  KpiDelta,
} from '../models/financials.model';
import { BusinessListItem } from '../ui-models/business-list-item.model';
import { BusinessService } from './business.service';

interface DateWindow {
  currentStart: Date;
  currentEnd: Date;
  previousStart: Date;
  previousEnd: Date;
  buckets: {
    key: string;
    year: number;
    monthIndex: number;
    dayStart?: number;
    dayEnd?: number;
    granularity: 'month' | 'week';
    startStr: string;
    endStr: string;
  }[];
}

function toIsoDate(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function endOfMonth(year: number, monthIndex: number): Date {
  return new Date(year, monthIndex + 1, 0);
}

function startOfMonth(year: number, monthIndex: number): Date {
  return new Date(year, monthIndex, 1);
}

function addDays(date: Date, days: number): Date {
  const copy = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  copy.setDate(copy.getDate() + days);
  return copy;
}

function buildDateWindow(
  period: FinancialPeriod,
  now = new Date(),
): DateWindow {
  if (period === '30d') {
    const currentEnd = addDays(now, 7);
    const currentStart = addDays(currentEnd, -29);
    const previousEnd = addDays(currentStart, -1);
    const previousStart = addDays(previousEnd, -29);

    const buckets: DateWindow['buckets'] = [];

    for (let i = 0; i < 6; i++) {
      const bStart = addDays(currentStart, i * 5);
      const bEnd = i === 5 ? currentEnd : addDays(bStart, 4);

      buckets.push({
        key: `${toIsoDate(bStart)}_${toIsoDate(bEnd)}`,
        year: bEnd.getFullYear(),
        monthIndex: bEnd.getMonth(),
        dayStart: bStart.getDate(),
        dayEnd: bEnd.getDate(),
        granularity: 'week',
        startStr: toIsoDate(bStart),
        endStr: toIsoDate(bEnd),
      });
    }

    return {
      currentStart,
      currentEnd,
      previousStart,
      previousEnd,
      buckets,
    };
  }

  const monthCount = period === '3m' ? 3 : period === '12m' ? 12 : 6;
  const endYear = now.getFullYear();
  const endMonth = now.getMonth();

  const currentStart = startOfMonth(
    endYear,
    endMonth - (monthCount - 1),
  );
  const currentEnd = endOfMonth(endYear, endMonth);

  const previousStart = startOfMonth(
    currentStart.getFullYear(),
    currentStart.getMonth() - monthCount,
  );
  const previousEnd = endOfMonth(
    currentStart.getFullYear(),
    currentStart.getMonth() - 1,
  );

  const buckets: DateWindow['buckets'] = [];

  for (let i = 0; i < monthCount; i++) {
    const bStart = startOfMonth(
      currentStart.getFullYear(),
      currentStart.getMonth() + i,
    );
    const bEnd = endOfMonth(bStart.getFullYear(), bStart.getMonth());

    buckets.push({
      key: `${bStart.getFullYear()}-${String(
        bStart.getMonth() + 1,
      ).padStart(2, '0')}`,
      year: bStart.getFullYear(),
      monthIndex: bStart.getMonth(),
      granularity: 'month',
      startStr: toIsoDate(bStart),
      endStr: toIsoDate(bEnd),
    });
  }

  return {
    currentStart,
    currentEnd,
    previousStart,
    previousEnd,
    buckets,
  };
}

function computeDelta(
  current: number,
  previous: number,
  higherIsBetter: boolean,
): KpiDelta {
  if (previous <= 0) {
    return {
      percent: null,
      direction: current > 0 ? 'up' : 'flat',
      isPositive: higherIsBetter ? current >= 0 : current <= 0,
      hasPrevious: false,
    };
  }

  const raw = ((current - previous) / previous) * 100;
  const rounded = Math.round(Math.abs(raw) * 10) / 10;

  if (rounded === 0) {
    return {
      percent: 0,
      direction: 'flat',
      isPositive: true,
      hasPrevious: true,
    };
  }

  const direction: 'up' | 'down' = raw > 0 ? 'up' : 'down';
  const isPositive = higherIsBetter
    ? direction === 'up'
    : direction === 'down';

  return {
    percent: rounded,
    direction,
    isPositive,
    hasPrevious: true,
  };
}

function roundMoney(value: number): number {
  return Math.round(value * 100) / 100;
}

@Injectable({ providedIn: 'root' })
export class FinancialsService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);
  private readonly businessService = inject(BusinessService);

  private readonly userExpensesSignal = signal<BusinessExpense[]>([]);

  readonly userExpenses = this.userExpensesSignal.asReadonly();

  /** Loads all businesses owned by the current user. */
  getOwnedBusinesses(): Observable<BusinessListItem[]> {
    return this.businessService
      .getMyBusinesses(1, 50)
      .pipe(map((page) => page.content));
  }

  /**
   * Loads real appointments from the backend for the selected businesses,
   * covering both the current and comparison periods.
   */
  loadAppointmentsForBusinesses(
    businessIds: number[],
    period: FinancialPeriod,
  ): Observable<FinancialAppointmentDto[]> {
    if (businessIds.length === 0) {
      return of([]);
    }

    const window = buildDateWindow(period);
    const startDate = toIsoDate(window.previousStart);
    const endDate = toIsoDate(window.currentEnd);

    const requests = businessIds.map((businessId) => {
      const params = new HttpParams()
        .set('businessId', businessId)
        .set('startDate', startDate)
        .set('endDate', endDate);

      return this.http
        .get<FinancialAppointmentDto[]>(
          `${this.baseUrl}/appointments`,
          { params },
        )
        .pipe(
          map((items) =>
            items.map((item) => ({
              ...item,
              price: Number(item.price ?? 0),
            })),
          ),
          catchError(() => of([] as FinancialAppointmentDto[])),
        );
    });

    return forkJoin(requests).pipe(
      map((lists) => lists.flat()),
    );
  }

  loadExpenses(): Observable<BusinessExpense[]> {
    return this.http
      .get<ExpenseResponseDto[]>(
        `${this.baseUrl}/financials/expenses`,
      )
      .pipe(
        map((items) =>
          items.map((item) => ({
            id: String(item.id),
            businessId: item.businessId,
            category: item.category,
            description: item.description ?? '',
            amount: Number(item.amount ?? 0),
            date: item.date,
          })),
        ),
        tap((expenses) => this.userExpensesSignal.set(expenses)),
      );
  }

  addExpense(input: CreateExpenseInput): Observable<BusinessExpense> {
    return this.http
      .post<ExpenseResponseDto>(
        `${this.baseUrl}/financials/expenses`,
        {
          ...input,
          amount: roundMoney(input.amount),
          description: input.description.trim(),
        },
      )
      .pipe(
        map((item) => ({
          id: String(item.id),
          businessId: item.businessId,
          category: item.category,
          description: item.description ?? '',
          amount: Number(item.amount ?? 0),
          date: item.date,
        })),
        tap((expense) =>
          this.userExpensesSignal.update((list) => [
            expense,
            ...list,
          ]),
        ),
      );
  }

  deleteExpense(expense: BusinessExpense): Observable<void> {
    return this.http
      .delete<void>(
        `${this.baseUrl}/financials/expenses/${encodeURIComponent(expense.id)}`,
      )
      .pipe(
        tap(() =>
          this.userExpensesSignal.update((list) =>
            list.filter((item) => item.id !== expense.id),
          ),
        ),
      );
  }

  buildDashboard(
    appointments: FinancialAppointmentDto[],
    expenses: BusinessExpense[],
    selectedBusinessIds: ReadonlySet<number>,
    period: FinancialPeriod,
  ): FinancialDashboardData {
    const window = buildDateWindow(period);

    const curStartStr = toIsoDate(window.currentStart);
    const curEndStr = toIsoDate(window.currentEnd);
    const prevStartStr = toIsoDate(window.previousStart);
    const prevEndStr = toIsoDate(window.previousEnd);

    const scopedAppointments = appointments.filter((a) =>
      selectedBusinessIds.has(a.businessId),
    );
    const scopedExpenses = expenses.filter((e) =>
      selectedBusinessIds.has(e.businessId),
    );

    const currentAppointments = scopedAppointments.filter(
      (a) => a.date >= curStartStr && a.date <= curEndStr,
    );
    const previousAppointments = scopedAppointments.filter(
      (a) => a.date >= prevStartStr && a.date <= prevEndStr,
    );

    const currentConfirmed = currentAppointments.filter(
      (a) => a.status === 'CONFIRMED',
    );
    const previousConfirmed = previousAppointments.filter(
      (a) => a.status === 'CONFIRMED',
    );
    const currentCancelled = currentAppointments.filter(
      (a) => a.status === 'CANCELLED',
    );

    const currentExpenses = scopedExpenses.filter(
      (e) => e.date >= curStartStr && e.date <= curEndStr,
    );
    const previousExpenses = scopedExpenses.filter(
      (e) => e.date >= prevStartStr && e.date <= prevEndStr,
    );

    const totalRevenue = roundMoney(
      currentConfirmed.reduce((sum, a) => sum + a.price, 0),
    );
    const prevRevenue = roundMoney(
      previousConfirmed.reduce((sum, a) => sum + a.price, 0),
    );

    const totalExpenses = roundMoney(
      currentExpenses.reduce((sum, e) => sum + e.amount, 0),
    );
    const prevExpenses = roundMoney(
      previousExpenses.reduce((sum, e) => sum + e.amount, 0),
    );

    const netProfit = roundMoney(totalRevenue - totalExpenses);
    const prevProfit = roundMoney(prevRevenue - prevExpenses);

    const averageTransaction =
      currentConfirmed.length > 0
        ? roundMoney(totalRevenue / currentConfirmed.length)
        : 0;

    const prevAverageTransaction =
      previousConfirmed.length > 0
        ? roundMoney(prevRevenue / previousConfirmed.length)
        : 0;

    const profitMargin =
      totalRevenue > 0
        ? Math.round((netProfit / totalRevenue) * 1000) / 10
        : null;

    const cancelledValue = roundMoney(
      currentCancelled.reduce((sum, a) => sum + a.price, 0),
    );

    const kpis: FinancialKpis = {
      totalRevenue,
      totalExpenses,
      netProfit,
      averageTransaction,
      profitMargin,
      confirmedBookings: currentConfirmed.length,
      cancelledBookings: currentCancelled.length,
      cancelledValue,
      revenueDelta: computeDelta(totalRevenue, prevRevenue, true),
      expensesDelta: computeDelta(totalExpenses, prevExpenses, false),
      profitDelta: computeDelta(netProfit, prevProfit, true),
      avgTransactionDelta: computeDelta(
        averageTransaction,
        prevAverageTransaction,
        true,
      ),
    };

    const trend: FinancialTrendPoint[] = window.buckets.map((bucket) => {
      const bucketAppts = currentConfirmed.filter(
        (a) => a.date >= bucket.startStr && a.date <= bucket.endStr,
      );
      const bucketExps = currentExpenses.filter(
        (e) => e.date >= bucket.startStr && e.date <= bucket.endStr,
      );

      const revenue = roundMoney(
        bucketAppts.reduce((sum, a) => sum + a.price, 0),
      );
      const expensesTotal = roundMoney(
        bucketExps.reduce((sum, e) => sum + e.amount, 0),
      );

      return {
        key: bucket.key,
        year: bucket.year,
        monthIndex: bucket.monthIndex,
        dayStart: bucket.dayStart,
        dayEnd: bucket.dayEnd,
        granularity: bucket.granularity,
        revenue,
        expenses: expensesTotal,
        profit: roundMoney(revenue - expensesTotal),
        bookingsCount: bucketAppts.length,
      };
    });

    const topServices = this.groupBreakdown(
      currentConfirmed,
      (a) => a.serviceNameKey ?? a.serviceName,
      (a) => a.serviceName,
      totalRevenue,
      (a) => a.serviceNameKey,
    );

    const topEmployees = this.groupBreakdown(
      currentConfirmed,
      (a) => `${a.employeeId}-${a.employeeName}`,
      (a) => a.employeeName,
      totalRevenue,
    );

    const paymentMethods = this.groupBreakdown(
      currentConfirmed,
      (a) => a.paymentMethod ?? 'PHYSICAL',
      (a) => a.paymentMethod ?? 'PHYSICAL',
      totalRevenue,
    );

    const expensesByCategory = this.groupExpensesByCategory(
      currentExpenses,
      totalExpenses,
    );

    const sortedExpenses = [...currentExpenses].sort(
      (a, b) => b.date.localeCompare(a.date),
    );

    return {
      kpis,
      trend,
      topServices,
      topEmployees,
      paymentMethods,
      expensesByCategory,
      periodExpenses: sortedExpenses,
    };
  }

  private groupBreakdown(
    items: FinancialAppointmentDto[],
    keyOf: (item: FinancialAppointmentDto) => string,
    labelOf: (item: FinancialAppointmentDto) => string,
    totalRevenue: number,
    labelKeyOf?: (item: FinancialAppointmentDto) => string | undefined,
  ): BreakdownRow[] {
    const mapByKey = new Map<
      string,
      {
        label: string;
        labelKey?: string;
        amount: number;
        count: number;
      }
    >();

    for (const item of items) {
      const key = keyOf(item);
      const existing = mapByKey.get(key);

      if (existing) {
        existing.amount = roundMoney(existing.amount + item.price);
        existing.count += 1;
      } else {
        mapByKey.set(key, {
          label: labelOf(item),
          labelKey: labelKeyOf?.(item),
          amount: roundMoney(item.price),
          count: 1,
        });
      }
    }

    return [...mapByKey.entries()]
      .map(([id, entry]) => ({
        id,
        label: entry.label,
        labelKey: entry.labelKey,
        amount: entry.amount,
        count: entry.count,
        sharePercent:
          totalRevenue > 0
            ? Math.round((entry.amount / totalRevenue) * 1000) / 10
            : 0,
      }))
      .sort((a, b) => b.amount - a.amount)
      .slice(0, 6);
  }

  private groupExpensesByCategory(
    expenses: BusinessExpense[],
    totalExpenses: number,
  ): ExpenseCategorySummary[] {
    const totals = new Map<
      ExpenseCategory,
      { amount: number; count: number }
    >();

    for (const exp of expenses) {
      const prev = totals.get(exp.category) ?? {
        amount: 0,
        count: 0,
      };

      prev.amount = roundMoney(prev.amount + exp.amount);
      prev.count += 1;
      totals.set(exp.category, prev);
    }

    return EXPENSE_CATEGORIES.filter((cat) => totals.has(cat))
      .map((category) => {
        const entry = totals.get(category)!;

        return {
          category,
          amount: entry.amount,
          count: entry.count,
          sharePercent:
            totalExpenses > 0
              ? Math.round((entry.amount / totalExpenses) * 1000) / 10
              : 0,
        };
      })
      .sort((a, b) => b.amount - a.amount);
  }
}
