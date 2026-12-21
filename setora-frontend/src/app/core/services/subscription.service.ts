import { Injectable, computed, signal } from '@angular/core';
import {
  BillingCycle,
  BillingTransaction,
  DEFAULT_RESOURCE_USAGE,
  PaymentMethodInfo,
  ResourceUsage,
  SUBSCRIPTION_PLANS,
  SubscriptionPlan,
  SubscriptionPlanId,
  TransactionKind,
  UserSubscription,
  exceedsPlanLimits,
  getPlanById,
  getPlanPrice,
} from '../models/subscription.model';
import { User } from '../models/user.model';

const STORAGE_PREFIX = 'setora_subscription_v3_';

function toIsoDate(date: Date): string {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function addMonths(date: Date, months: number): Date {
  const result = new Date(date.getFullYear(), date.getMonth() + months, date.getDate());
  const expectedMonth = (((date.getMonth() + months) % 12) + 12) % 12;
  if (result.getMonth() !== expectedMonth) {
    return new Date(date.getFullYear(), date.getMonth() + months + 1, 0);
  }
  return result;
}

function addYears(date: Date, years: number): Date {
  return addMonths(date, years * 12);
}

function computePeriodEnd(start: Date, cycle: BillingCycle): Date {
  return cycle === 'yearly' ? addYears(start, 1) : addMonths(start, 1);
}

function isValidPlanId(value: string): value is SubscriptionPlanId {
  return SUBSCRIPTION_PLANS.some((p) => p.id === value);
}

function createInitialSubscription(user: User, referenceDate = new Date()): UserSubscription {
  const holderName = `${user.firstName} ${user.lastName}`.trim() || user.username;
  const periodStart = new Date(referenceDate.getFullYear(), referenceDate.getMonth(), 1);
  const periodEnd = computePeriodEnd(periodStart, 'monthly');
  const firstPaymentDate = addMonths(periodStart, -4);

  const enterprisePlan = getPlanById('enterprise');
  const transactions: BillingTransaction[] = [];

  for (let offset = 0; offset <= 4; offset++) {
    const txDate = addMonths(periodStart, -offset);
    transactions.push({
      id: `TX-${txDate.getFullYear()}${String(txDate.getMonth() + 1).padStart(2, '0')}-${100 + (4 - offset)}`,
      date: toIsoDate(txDate),
      planId: 'enterprise',
      billingCycle: 'monthly',
      kind: offset === 4 ? 'INITIAL' : 'RENEWAL',
      amount: enterprisePlan.monthlyPrice,
      currency: enterprisePlan.currency,
      status: 'PAID',
      paymentBrand: 'Visa',
      paymentLast4: '4242',
    });
  }

  return {
    planId: 'enterprise',
    status: 'ACTIVE',
    billingCycle: 'monthly',
    autoRenew: true,
    startDate: toIsoDate(firstPaymentDate),
    currentPeriodStart: toIsoDate(periodStart),
    currentPeriodEnd: toIsoDate(periodEnd),
    nextBillingDate: toIsoDate(periodEnd),
    cancelledAt: null,
    paymentMethod: {
      brand: 'Visa',
      last4: '4242',
      expiryMonth: 8,
      expiryYear: referenceDate.getFullYear() + 2,
      holderName,
    },
    transactions,
  };
}

@Injectable({ providedIn: 'root' })
export class SubscriptionService {
  private loadedUserId: number | null = null;
  private readonly subscriptionSignal = signal<UserSubscription | null>(null);
  private readonly usageSignal = signal<ResourceUsage>({ ...DEFAULT_RESOURCE_USAGE });

  readonly plans: readonly SubscriptionPlan[] = SUBSCRIPTION_PLANS;
  readonly subscription = this.subscriptionSignal.asReadonly();
  readonly usage = this.usageSignal.asReadonly();

  readonly currentPlan = computed<SubscriptionPlan>(() => {
    const sub = this.subscriptionSignal();
    return getPlanById(sub?.planId ?? 'enterprise');
  });

  readonly currentPrice = computed<number>(() => {
    const sub = this.subscriptionSignal();
    if (!sub) return 0;
    return getPlanPrice(this.currentPlan(), sub.billingCycle);
  });

  loadForUser(user: User): void {
    if (this.loadedUserId === user.id && this.subscriptionSignal() !== null) {
      return;
    }

    this.loadedUserId = user.id;
    const stored = this.readFromStorage(user.id);
    if (stored) {
      this.subscriptionSignal.set(stored);
    } else {
      const initial = createInitialSubscription(user);
      this.subscriptionSignal.set(initial);
      this.saveToStorage(user.id, initial);
    }
  }

  changePlan(
    planId: SubscriptionPlanId,
    billingCycle: BillingCycle,
    usageOverride?: ResourceUsage,
  ): boolean {
    const current = this.subscriptionSignal();
    if (!current) return false;

    const currentPlan = getPlanById(current.planId);
    const nextPlan = getPlanById(planId);
    const activeUsage = usageOverride ?? this.usageSignal();

    if (exceedsPlanLimits(activeUsage, nextPlan)) {
      return false;
    }

    const now = new Date();
    const today = toIsoDate(now);
    const nextPrice = getPlanPrice(nextPlan, billingCycle);

    const periodStart = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    const periodEnd = computePeriodEnd(periodStart, billingCycle);
    const periodEndIso = toIsoDate(periodEnd);

    const isFree = planId === 'free';
    const nextAutoRenew = !isFree;

    let kind: TransactionKind;
    if (planId === current.planId && billingCycle !== current.billingCycle) {
      kind = 'CYCLE_SWITCH';
    } else if (nextPlan.monthlyPrice > currentPlan.monthlyPrice) {
      kind = 'UPGRADE';
    } else {
      kind = 'DOWNGRADE';
    }

    const updatedTransactions = [...current.transactions];
    if (nextPrice > 0) {
      updatedTransactions.unshift({
        id: `TX-${Date.now()}`,
        date: today,
        planId,
        billingCycle,
        kind,
        amount: nextPrice,
        currency: nextPlan.currency,
        status: 'PAID',
        paymentBrand: current.paymentMethod?.brand,
        paymentLast4: current.paymentMethod?.last4,
      });
    }

    const updated: UserSubscription = {
      ...current,
      planId,
      billingCycle: isFree ? 'monthly' : billingCycle,
      status: 'ACTIVE',
      autoRenew: nextAutoRenew,
      startDate: current.startDate || today,
      currentPeriodStart: today,
      currentPeriodEnd: periodEndIso,
      nextBillingDate: !isFree && nextAutoRenew ? periodEndIso : null,
      cancelledAt: null,
      transactions: updatedTransactions,
    };

    this.commit(updated);
    return true;
  }

  cancelSubscription(): void {
    const current = this.subscriptionSignal();
    if (!current || current.status === 'CANCELLED' || current.planId === 'free') return;

    const updated: UserSubscription = {
      ...current,
      status: 'CANCELLED',
      autoRenew: false,
      nextBillingDate: null,
      cancelledAt: toIsoDate(new Date()),
    };

    this.commit(updated);
  }

  resumeSubscription(): void {
    const current = this.subscriptionSignal();
    if (!current || current.status === 'ACTIVE') return;

    const isFree = current.planId === 'free';
    const autoRenew = !isFree;
    const updated: UserSubscription = {
      ...current,
      status: 'ACTIVE',
      autoRenew,
      nextBillingDate: autoRenew ? current.currentPeriodEnd : null,
      cancelledAt: null,
    };

    this.commit(updated);
  }

  setAutoRenew(enabled: boolean): void {
    const current = this.subscriptionSignal();
    if (!current || current.status !== 'ACTIVE' || current.planId === 'free') return;

    const updated: UserSubscription = {
      ...current,
      autoRenew: enabled,
      nextBillingDate: enabled ? current.currentPeriodEnd : null,
    };

    this.commit(updated);
  }

  updatePaymentMethod(paymentMethod: PaymentMethodInfo): void {
    const current = this.subscriptionSignal();
    if (!current) return;

    const updated: UserSubscription = {
      ...current,
      paymentMethod: { ...paymentMethod },
    };

    this.commit(updated);
  }

  reset(): void {
    this.loadedUserId = null;
    this.subscriptionSignal.set(null);
  }

  private commit(next: UserSubscription): void {
    this.subscriptionSignal.set(next);
    if (this.loadedUserId !== null) {
      this.saveToStorage(this.loadedUserId, next);
    }
  }

  private readFromStorage(userId: number): UserSubscription | null {
    if (typeof localStorage === 'undefined') return null;
    try {
      const raw = localStorage.getItem(`${STORAGE_PREFIX}${userId}`);
      if (!raw) return null;
      const parsed = JSON.parse(raw) as UserSubscription;
      if (
        !parsed ||
        typeof parsed.planId !== 'string' ||
        !isValidPlanId(parsed.planId) ||
        !Array.isArray(parsed.transactions)
      ) {
        return null;
      }
      return parsed;
    } catch {
      return null;
    }
  }

  private saveToStorage(userId: number, value: UserSubscription): void {
    if (typeof localStorage === 'undefined') return;
    try {
      localStorage.setItem(`${STORAGE_PREFIX}${userId}`, JSON.stringify(value));
    } catch {
      // Ignore storage quota / privacy mode errors
    }
  }
}
