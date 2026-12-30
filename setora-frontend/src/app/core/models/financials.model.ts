
import { AppointmentStatus } from './enums/appointment-status.model';
import { PaymentMethod } from './enums/payment-method.model';

export type FinancialPeriod = '30d' | '3m' | '6m' | '12m';

export type ExpenseCategory =
  | 'RENT'
  | 'SUPPLIES'
  | 'SALARIES'
  | 'UTILITIES'
  | 'MARKETING'
  | 'OTHER';

export const EXPENSE_CATEGORIES: readonly ExpenseCategory[] = [
  'RENT',
  'SUPPLIES',
  'SALARIES',
  'UTILITIES',
  'MARKETING',
  'OTHER',
];

export interface FinancialAppointmentDto {
  id: number;
  businessId: number;
  serviceId: number;
  serviceName: string;
  serviceNameKey?: string;
  durationMinutes: number;
  clientId: number | null;
  clientName: string;
  employeeId: number;
  employeeName: string;
  date: string; // YYYY-MM-DD
  startTime: string;
  endTime: string;
  status: AppointmentStatus;
  price: number;
  paymentMethod: PaymentMethod;
  clientNote: string | null;
}

export interface BusinessExpense {
  id: string;
  businessId: number;
  category: ExpenseCategory;
  description: string;
  amount: number;
  date: string; // YYYY-MM-DD
}

export interface CreateExpenseInput {
  businessId: number;
  category: ExpenseCategory;
  description: string;
  amount: number;
  date: string;
}

export interface KpiDelta {
  percent: number | null;
  direction: 'up' | 'down' | 'flat';
  isPositive: boolean;
  hasPrevious: boolean;
}

export interface FinancialKpis {
  totalRevenue: number;
  totalExpenses: number;
  netProfit: number;
  averageTransaction: number;
  profitMargin: number | null;
  confirmedBookings: number;
  cancelledBookings: number;
  cancelledValue: number;
  revenueDelta: KpiDelta;
  expensesDelta: KpiDelta;
  profitDelta: KpiDelta;
  avgTransactionDelta: KpiDelta;
}

export interface FinancialTrendPoint {
  key: string;
  year: number;
  monthIndex: number; // 0..11
  dayStart?: number;
  dayEnd?: number;
  granularity: 'month' | 'week';
  revenue: number;
  expenses: number;
  profit: number;
  bookingsCount: number;
}

export interface BreakdownRow {
  id: string;
  label: string;
  labelKey?: string;
  sublabel?: string;
  amount: number;
  count: number;
  sharePercent: number;
}

export interface ExpenseCategorySummary {
  category: ExpenseCategory;
  amount: number;
  count: number;
  sharePercent: number;
}

export interface FinancialDashboardData {
  kpis: FinancialKpis;
  trend: FinancialTrendPoint[];
  topServices: BreakdownRow[];
  topEmployees: BreakdownRow[];
  paymentMethods: BreakdownRow[];
  expensesByCategory: ExpenseCategorySummary[];
  periodExpenses: BusinessExpense[];
}

export interface ExpenseResponseDto {
  id: number;
  businessId: number;
  category: ExpenseCategory;
  description: string;
  amount: number;
  date: string;
}
