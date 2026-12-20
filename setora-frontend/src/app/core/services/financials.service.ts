import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import { API_BASE_URL } from '../api/api.config';
import {
  BreakdownRow,
  BusinessExpense,
  CreateExpenseInput,
  EXPENSE_CATEGORIES,
  ExpenseCategory,
  ExpenseCategorySummary,
  FinancialAppointmentDto,
  FinancialDashboardData,
  FinancialKpis,
  FinancialPeriod,
  FinancialTrendPoint,
  KpiDelta,
} from '../models/financials.model';
import { BusinessListItem } from '../ui-models/business-list-item.model';
import { BusinessService } from './business.service';

const USER_EXPENSES_STORAGE_KEY = 'setora_financial_user_expenses_v1';
const DISMISSED_MOCK_EXPENSES_KEY = 'setora_financial_dismissed_mock_expenses_v1';

interface MockServiceSpec {
  id: number;
  name: string;
  nameKey: string;
  price: number;
  duration: number;
}

const MOCK_SERVICES: readonly MockServiceSpec[] = [
  {
    id: -101,
    name: 'Haircut & Styling',
    nameKey: 'FINANCIALS.MOCK_SERVICES.HAIRCUT_STYLING',
    price: 140,
    duration: 45,
  },
  {
    id: -102,
    name: 'Relaxing Massage',
    nameKey: 'FINANCIALS.MOCK_SERVICES.RELAXING_MASSAGE',
    price: 180,
    duration: 60,
  },
  {
    id: -103,
    name: 'Facial Treatment',
    nameKey: 'FINANCIALS.MOCK_SERVICES.FACIAL_TREATMENT',
    price: 210,
    duration: 60,
  },
  {
    id: -104,
    name: 'Gel Manicure',
    nameKey: 'FINANCIALS.MOCK_SERVICES.GEL_MANICURE',
    price: 110,
    duration: 45,
  },
  {
    id: -105,
    name: 'Color & Balayage',
    nameKey: 'FINANCIALS.MOCK_SERVICES.COLOR_BALAYAGE',
    price: 260,
    duration: 90,
  },
];

const MOCK_EMPLOYEES = [
  { id: -201, name: 'Ioana Radu' },
  { id: -202, name: 'Andrei Popescu' },
  { id: -203, name: 'Elena Dumitrescu' },
  { id: -204, name: 'Ana Dobre' },
] as const;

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

function seededRandom(seed: number): () => number {
  let state = seed >>> 0 || 1;
  return () => {
    state = (1664525 * state + 1013904223) >>> 0;
    return state / 4294967296;
  };
}

function buildDateWindow(period: FinancialPeriod, now = new Date()): DateWindow {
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

    return { currentStart, currentEnd, previousStart, previousEnd, buckets };
  }

  const monthCount = period === '3m' ? 3 : period === '12m' ? 12 : 6;
  const endYear = now.getFullYear();
  const endMonth = now.getMonth();

  const currentStart = startOfMonth(endYear, endMonth - (monthCount - 1));
  const currentEnd = endOfMonth(endYear, endMonth);
  const previousStart = startOfMonth(
    currentStart.getFullYear(),
    currentStart.getMonth() - monthCount,
  );
  const previousEnd = endOfMonth(currentStart.getFullYear(), currentStart.getMonth() - 1);

  const buckets: DateWindow['buckets'] = [];
  for (let i = 0; i < monthCount; i++) {
    const bStart = startOfMonth(currentStart.getFullYear(), currentStart.getMonth() + i);
    const bEnd = endOfMonth(bStart.getFullYear(), bStart.getMonth());
    buckets.push({
      key: `${bStart.getFullYear()}-${String(bStart.getMonth() + 1).padStart(2, '0')}`,
      year: bStart.getFullYear(),
      monthIndex: bStart.getMonth(),
      granularity: 'month',
      startStr: toIsoDate(bStart),
      endStr: toIsoDate(bEnd),
    });
  }

  return { currentStart, currentEnd, previousStart, previousEnd, buckets };
}

function computeDelta(current: number, previous: number, higherIsBetter: boolean): KpiDelta {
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
    return { percent: 0, direction: 'flat', isPositive: true, hasPrevious: true };
  }

  const direction: 'up' | 'down' = raw > 0 ? 'up' : 'down';
  const isPositive = higherIsBetter ? direction === 'up' : direction === 'down';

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

  private readonly userExpensesSignal = signal<BusinessExpense[]>(this.loadStoredUserExpenses());
  private readonly dismissedMockIdsSignal = signal<ReadonlySet<string>>(
    this.loadDismissedMockIds(),
  );

  readonly userExpenses = this.userExpensesSignal.asReadonly();
  readonly dismissedMockIds = this.dismissedMockIdsSignal.asReadonly();

  /** Încarcă toate businessurile deținute de utilizatorul curent (GET /api/businesses/me). */
  getOwnedBusinesses(): Observable<BusinessListItem[]> {
    return this.businessService.getMyBusinesses(1, 50).pipe(map((page) => page.content));
  }

  /**
   * Încarcă programările reale din backend (GET /api/appointments?businessId=&startDate=&endDate=)
   * pentru businessurile selectate, acoperind atât perioada curentă cât și perioada de comparație.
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
        .get<FinancialAppointmentDto[]>(`${this.baseUrl}/appointments`, { params })
        .pipe(
          map((items) =>
            items.map((item) => ({
              ...item,
              price: Number(item.price ?? 0),
              isMock: false,
            })),
          ),
          catchError(() => of([] as FinancialAppointmentDto[])),
        );
    });

    return forkJoin(requests).pipe(map((lists) => lists.flat()));
  }

  /**
   * Generează programări mock deterministe pe ultimele 24 luni pentru businessurile deținute,
   * completând istoricul financiar acolo unde backend-ul are puține sau zero programări.
   */
  generateMockAppointments(businessIds: number[], now = new Date()): FinancialAppointmentDto[] {
    const mock: FinancialAppointmentDto[] = [];
    const seasonalWave = [0.88, 1.02, 0.94, 1.1, 1.04, 1.24];
    let mockIdCounter = -1;

    for (const businessId of businessIds) {
      const rand = seededRandom(businessId * 7919 + 1337);
      const scale = 0.78 + rand() * 0.44;

      for (let monthOffset = 23; monthOffset >= 0; monthOffset--) {
        const monthStart = startOfMonth(now.getFullYear(), now.getMonth() - monthOffset);
        const daysInMonth = endOfMonth(monthStart.getFullYear(), monthStart.getMonth()).getDate();
        const maxDay =
          monthOffset === 0 ? Math.max(5, Math.min(now.getDate(), daysInMonth)) : daysInMonth;

        const growthFactor = 0.78 + ((23 - monthOffset) / 23) * 0.36;
        const wave = seasonalWave[(23 - monthOffset) % seasonalWave.length];
        const count = Math.max(8, Math.round(14 * scale * growthFactor * wave));

        for (let i = 0; i < count; i++) {
          const service = MOCK_SERVICES[Math.floor(rand() * MOCK_SERVICES.length)];
          const employee = MOCK_EMPLOYEES[Math.floor(rand() * MOCK_EMPLOYEES.length)];
          const day = Math.max(1, Math.min(maxDay, Math.floor(rand() * maxDay) + 1));
          const hour = 9 + Math.floor(rand() * 9);
          const dateStr = `${monthStart.getFullYear()}-${String(monthStart.getMonth() + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
          const startTime = `${String(hour).padStart(2, '0')}:00`;
          const endTime = `${String(hour + 1).padStart(2, '0')}:00`;
          const isCancelled = rand() < 0.08;
          const priceFactor = 0.92 + rand() * 0.18;

          mock.push({
            id: mockIdCounter--,
            businessId,
            serviceId: service.id,
            serviceName: service.name,
            serviceNameKey: service.nameKey,
            durationMinutes: service.duration,
            clientId: null,
            clientName: 'Client',
            employeeId: employee.id,
            employeeName: employee.name,
            date: dateStr,
            startTime,
            endTime,
            status: isCancelled ? 'CANCELLED' : 'CONFIRMED',
            price: Math.round((service.price * priceFactor) / 5) * 5,
            paymentMethod: rand() < 0.42 ? 'ONLINE' : 'PHYSICAL',
            clientNote: null,
            isMock: true,
          });
        }
      }
    }

    return mock;
  }

  /**
   * Generează cheltuieli operaționale mock deterministe pe ultimele 24 luni pentru businessurile
   * deținute (fără dependență de localStorage pentru inițializare, astfel încât apar instant).
   */
  generateMockExpenses(
    businessIds: number[],
    referenceAppointments: FinancialAppointmentDto[],
    now = new Date(),
  ): BusinessExpense[] {
    const dismissed = this.dismissedMockIdsSignal();
    const expenses: BusinessExpense[] = [];

    for (const businessId of businessIds) {
      const rand = seededRandom(businessId * 3571 + 911);
      const monthlyRev = new Map<string, number>();

      for (const appt of referenceAppointments) {
        if (appt.businessId === businessId && appt.status === 'CONFIRMED') {
          const ym = appt.date.slice(0, 7);
          monthlyRev.set(ym, (monthlyRev.get(ym) ?? 0) + appt.price);
        }
      }

      for (let mOffset = 0; mOffset < 24; mOffset++) {
        const monthDate = startOfMonth(now.getFullYear(), now.getMonth() - mOffset);
        const ym = `${monthDate.getFullYear()}-${String(monthDate.getMonth() + 1).padStart(2, '0')}`;
        const daysInMonth = endOfMonth(monthDate.getFullYear(), monthDate.getMonth()).getDate();
        const maxDay =
          mOffset === 0 ? Math.max(5, Math.min(now.getDate(), daysInMonth)) : daysInMonth;

        const rev = monthlyRev.get(ym) ?? 0;
        const baseRev = rev > 0 ? rev : 2800 + Math.round(rand() * 900);
        // Cheltuieli ușor mai eficiente în lunile recente (~32% vs ~36%)
        const efficiency = mOffset < 6 ? 0.94 : 1.03;

        const entries: {
          suffix: string;
          category: ExpenseCategory;
          descriptionKey: string;
          amount: number;
          day: number;
        }[] = [
          {
            suffix: 'rent',
            category: 'RENT',
            descriptionKey: 'FINANCIALS.STARTER_EXPENSE.RENT',
            amount: Math.max(320, Math.round((baseRev * 0.14 * efficiency) / 10) * 10),
            day: Math.min(3, maxDay),
          },
          {
            suffix: 'supplies',
            category: 'SUPPLIES',
            descriptionKey: 'FINANCIALS.STARTER_EXPENSE.SUPPLIES',
            amount: Math.max(160, Math.round((baseRev * 0.09 * efficiency) / 10) * 10),
            day: Math.min(10, maxDay),
          },
          {
            suffix: 'utilities',
            category: 'UTILITIES',
            descriptionKey: 'FINANCIALS.STARTER_EXPENSE.UTILITIES',
            amount: Math.max(95, Math.round((baseRev * 0.05 * efficiency) / 10) * 10),
            day: Math.min(15, maxDay),
          },
          {
            suffix: 'marketing',
            category: 'MARKETING',
            descriptionKey: 'FINANCIALS.STARTER_EXPENSE.MARKETING',
            amount: Math.max(110, Math.round((baseRev * 0.05 * efficiency) / 10) * 10),
            day: Math.min(20, maxDay),
          },
        ];

        for (const item of entries) {
          const id = `mock-exp-${businessId}-${ym}-${item.suffix}`;
          if (dismissed.has(id)) continue;

          expenses.push({
            id,
            businessId,
            category: item.category,
            description: '',
            descriptionKey: item.descriptionKey,
            amount: item.amount,
            date: `${ym}-${String(item.day).padStart(2, '0')}`,
            isStarter: true,
          });
        }
      }
    }

    return expenses;
  }

  addExpense(input: CreateExpenseInput): BusinessExpense {
    const expense: BusinessExpense = {
      id: `exp-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
      businessId: input.businessId,
      category: input.category,
      description: input.description.trim(),
      amount: roundMoney(input.amount),
      date: input.date,
      isStarter: false,
    };

    this.userExpensesSignal.update((list) => {
      const next = [expense, ...list];
      this.saveStoredUserExpenses(next);
      return next;
    });

    return expense;
  }

  deleteExpense(expense: BusinessExpense): void {
    if (expense.isStarter) {
      this.dismissedMockIdsSignal.update((set) => {
        const next = new Set(set);
        next.add(expense.id);
        this.saveDismissedMockIds(next);
        return next;
      });
      return;
    }

    this.userExpensesSignal.update((list) => {
      const next = list.filter((e) => e.id !== expense.id);
      this.saveStoredUserExpenses(next);
      return next;
    });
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

    const scopedAppointments = appointments.filter((a) => selectedBusinessIds.has(a.businessId));
    const scopedExpenses = expenses.filter((e) => selectedBusinessIds.has(e.businessId));

    const currentAppointments = scopedAppointments.filter(
      (a) => a.date >= curStartStr && a.date <= curEndStr,
    );
    const previousAppointments = scopedAppointments.filter(
      (a) => a.date >= prevStartStr && a.date <= prevEndStr,
    );

    const currentConfirmed = currentAppointments.filter((a) => a.status === 'CONFIRMED');
    const previousConfirmed = previousAppointments.filter((a) => a.status === 'CONFIRMED');
    const currentCancelled = currentAppointments.filter((a) => a.status === 'CANCELLED');

    const currentExpenses = scopedExpenses.filter(
      (e) => e.date >= curStartStr && e.date <= curEndStr,
    );
    const previousExpenses = scopedExpenses.filter(
      (e) => e.date >= prevStartStr && e.date <= prevEndStr,
    );

    const totalRevenue = roundMoney(currentConfirmed.reduce((sum, a) => sum + a.price, 0));
    const prevRevenue = roundMoney(previousConfirmed.reduce((sum, a) => sum + a.price, 0));

    const totalExpenses = roundMoney(currentExpenses.reduce((sum, e) => sum + e.amount, 0));
    const prevExpenses = roundMoney(previousExpenses.reduce((sum, e) => sum + e.amount, 0));

    const netProfit = roundMoney(totalRevenue - totalExpenses);
    const prevProfit = roundMoney(prevRevenue - prevExpenses);

    const averageTransaction =
      currentConfirmed.length > 0 ? roundMoney(totalRevenue / currentConfirmed.length) : 0;
    const prevAverageTransaction =
      previousConfirmed.length > 0 ? roundMoney(prevRevenue / previousConfirmed.length) : 0;

    const profitMargin =
      totalRevenue > 0 ? Math.round((netProfit / totalRevenue) * 1000) / 10 : null;

    const cancelledValue = roundMoney(currentCancelled.reduce((sum, a) => sum + a.price, 0));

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
      avgTransactionDelta: computeDelta(averageTransaction, prevAverageTransaction, true),
    };

    const trend: FinancialTrendPoint[] = window.buckets.map((bucket) => {
      const bucketAppts = currentConfirmed.filter(
        (a) => a.date >= bucket.startStr && a.date <= bucket.endStr,
      );
      const bucketExps = currentExpenses.filter(
        (e) => e.date >= bucket.startStr && e.date <= bucket.endStr,
      );

      const revenue = roundMoney(bucketAppts.reduce((sum, a) => sum + a.price, 0));
      const expensesTotal = roundMoney(bucketExps.reduce((sum, e) => sum + e.amount, 0));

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

    const expensesByCategory = this.groupExpensesByCategory(currentExpenses, totalExpenses);

    const sortedExpenses = [...currentExpenses].sort((a, b) => b.date.localeCompare(a.date));
    const hasOnlyStarterExpenses =
      sortedExpenses.length > 0 && sortedExpenses.every((e) => e.isStarter === true);

    return {
      kpis,
      trend,
      topServices,
      topEmployees,
      paymentMethods,
      expensesByCategory,
      periodExpenses: sortedExpenses,
      hasOnlyStarterExpenses,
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
      { label: string; labelKey?: string; amount: number; count: number }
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
        sharePercent: totalRevenue > 0 ? Math.round((entry.amount / totalRevenue) * 1000) / 10 : 0,
      }))
      .sort((a, b) => b.amount - a.amount)
      .slice(0, 6);
  }

  private groupExpensesByCategory(
    expenses: BusinessExpense[],
    totalExpenses: number,
  ): ExpenseCategorySummary[] {
    const totals = new Map<ExpenseCategory, { amount: number; count: number }>();

    for (const exp of expenses) {
      const prev = totals.get(exp.category) ?? { amount: 0, count: 0 };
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
            totalExpenses > 0 ? Math.round((entry.amount / totalExpenses) * 1000) / 10 : 0,
        };
      })
      .sort((a, b) => b.amount - a.amount);
  }

  private loadStoredUserExpenses(): BusinessExpense[] {
    if (typeof localStorage === 'undefined') {
      return [];
    }
    try {
      const raw = localStorage.getItem(USER_EXPENSES_STORAGE_KEY);
      if (!raw) return [];
      const parsed = JSON.parse(raw);
      return Array.isArray(parsed) ? parsed : [];
    } catch {
      return [];
    }
  }

  private saveStoredUserExpenses(expenses: BusinessExpense[]): void {
    if (typeof localStorage === 'undefined') return;
    try {
      localStorage.setItem(USER_EXPENSES_STORAGE_KEY, JSON.stringify(expenses));
    } catch {
      // ignore storage quota errors
    }
  }

  private loadDismissedMockIds(): ReadonlySet<string> {
    if (typeof localStorage === 'undefined') {
      return new Set();
    }
    try {
      const raw = localStorage.getItem(DISMISSED_MOCK_EXPENSES_KEY);
      if (!raw) return new Set();
      const parsed = JSON.parse(raw);
      return Array.isArray(parsed) ? new Set<string>(parsed.map(String)) : new Set();
    } catch {
      return new Set();
    }
  }

  private saveDismissedMockIds(ids: ReadonlySet<string>): void {
    if (typeof localStorage === 'undefined') return;
    try {
      localStorage.setItem(DISMISSED_MOCK_EXPENSES_KEY, JSON.stringify([...ids]));
    } catch {
      // ignore storage quota errors
    }
  }
}
