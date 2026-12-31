import { computed, inject, Injectable, signal } from '@angular/core';
import { Observable, forkJoin, of, timer } from 'rxjs';
import {
  concatMap,
  defaultIfEmpty,
  filter,
  finalize,
  map,
  switchMap,
  take,
  tap,
} from 'rxjs/operators';
import {
  BillingCycle,
  BillingTransaction,
  EMPTY_RESOURCE_USAGE,
  ResourceUsage,
  SUBSCRIPTION_PLANS,
  SubscriptionPlan,
  SubscriptionPlanId,
  TransactionKind,
  UserSubscription,
  exceedsPlanLimits,
  getPlanPrice,
} from '../models/subscription.model';
import {
  SubscriptionApi,
  SubscriptionPlanPricesResponse,
  SubscriptionResponse,
  SubscriptionTransactionResponse,
} from '../api/subscription.api';

@Injectable({ providedIn: 'root' })
export class SubscriptionService {
  private readonly api = inject(SubscriptionApi);

  private readonly plansSignal = signal<readonly SubscriptionPlan[]>(SUBSCRIPTION_PLANS);
  private readonly subscriptionSignal = signal<UserSubscription | null>(null);
  private readonly usageSignal = signal<ResourceUsage>({
    ...EMPTY_RESOURCE_USAGE,
  });
  private readonly loadingSignal = signal(false);
  private readonly errorSignal = signal<string | null>(null);

  readonly plans = this.plansSignal.asReadonly();
  readonly subscription = this.subscriptionSignal.asReadonly();
  readonly usage = this.usageSignal.asReadonly();
  readonly loading = this.loadingSignal.asReadonly();
  readonly error = this.errorSignal.asReadonly();

  readonly currentPlan = computed<SubscriptionPlan>(() =>
    this.getPlan(this.subscriptionSignal()?.planId ?? 'free'),
  );

  readonly currentPrice = computed<number>(() => {
    const sub = this.subscriptionSignal();

    if (!sub || sub.planId === 'free') {
      return 0;
    }

    return this.getPlanPrice(this.currentPlan(), sub.billingCycle);
  });

  getPlan(id: SubscriptionPlanId): SubscriptionPlan {
    return this.plansSignal().find((plan) => plan.id === id) ?? this.plansSignal()[0];
  }

  getPlanPrice(plan: SubscriptionPlan, cycle: BillingCycle): number {
    return getPlanPrice(plan, cycle);
  }

  loadForUser(): void {
    this.subscriptionSignal.set(null);
    this.loadingSignal.set(true);
    this.errorSignal.set(null);

    forkJoin({
      plans: this.api.getPlans(),
      subscription: this.api.getMySubscription(),
      transactions: this.api.getTransactions(),
      usage: this.api.getUsage(),
    })
      .pipe(
        tap(({ plans, subscription, transactions, usage }) => {
          this.plansSignal.set(this.mergePlanPrices(plans));
          this.subscriptionSignal.set(this.mapSubscription(subscription, transactions));
          this.usageSignal.set({ ...usage.usage });
        }),
        finalize(() => this.loadingSignal.set(false)),
      )
      .subscribe({
        error: (error: unknown) => {
          this.errorSignal.set('Failed to load subscription information.');
          console.error('Failed to load subscription data:', error);
        },
      });
  }

  private mergePlanPrices(prices: SubscriptionPlanPricesResponse[]): readonly SubscriptionPlan[] {
    const requiredPlanIds: SubscriptionPlanId[] = ['free', 'basic', 'pro', 'enterprise'];

    const priceMap = new Map<SubscriptionPlanId, SubscriptionPlanPricesResponse>();

    for (const price of prices) {
      priceMap.set(price.id, price);
    }

    for (const id of requiredPlanIds) {
      const price = priceMap.get(id);

      if (
        !price ||
        !Number.isFinite(price.monthlyPrice) ||
        !Number.isFinite(price.yearlyPrice) ||
        price.monthlyPrice < 0 ||
        price.yearlyPrice < 0 ||
        !price.currency ||
        !this.isValidLimits(price.limits)
      ) {
        throw new Error(`Missing or invalid pricing or limits for plan: ${id}`);
      }
    }

    return SUBSCRIPTION_PLANS.map((plan) => {
      const price = priceMap.get(plan.id);

      if (!price) {
        return plan;
      }

      return {
        ...plan,
        monthlyPrice: price.monthlyPrice,
        yearlyPrice: price.yearlyPrice,
        currency: price.currency.toUpperCase(),
        limits: { ...price.limits },
      };
    });
  }

  private isValidLimits(limits: SubscriptionPlanPricesResponse['limits'] | undefined): boolean {
    if (!limits) {
      return false;
    }

    return (
      Number.isFinite(limits.employees) &&
      limits.employees >= 0 &&
      Number.isFinite(limits.activeServices) &&
      limits.activeServices >= 0 &&
      Number.isFinite(limits.monthlyBookings) &&
      limits.monthlyBookings >= 0 &&
      Number.isFinite(limits.businesses) &&
      limits.businesses >= 0
    );
  }

  refresh(): Observable<void> {
    this.loadingSignal.set(true);
    this.errorSignal.set(null);

    return forkJoin({
      subscription: this.api.getMySubscription(),
      transactions: this.api.getTransactions(),
      usage: this.api.getUsage(),
    }).pipe(
      tap(({ subscription, transactions, usage }) => {
        this.subscriptionSignal.set(this.mapSubscription(subscription, transactions));
        this.usageSignal.set({ ...usage.usage });
      }),
      map(() => void 0),
      tap({
        error: (error: unknown) => {
          this.errorSignal.set('Failed to load subscription information.');
          console.error('Subscription refresh failed:', error);
        },
      }),
      finalize(() => this.loadingSignal.set(false)),
    );
  }

  changePlan(
    planId: SubscriptionPlanId,
    billingCycle: BillingCycle,
    usageOverride?: ResourceUsage,
  ): Observable<boolean> {
    const current = this.subscriptionSignal();

    if (!current) {
      return of(false);
    }

    if (planId === current.planId && billingCycle === current.billingCycle) {
      return of(false);
    }

    if (planId === 'free') {
      return this.cancelSubscription().pipe(map(() => true));
    }

    const planOrder: SubscriptionPlanId[] = ['free', 'basic', 'pro', 'enterprise'];

    const isDowngrade = planOrder.indexOf(planId) < planOrder.indexOf(current.planId);

    if (
      isDowngrade &&
      exceedsPlanLimits(usageOverride ?? this.usageSignal(), this.getPlan(planId))
    ) {
      return of(false);
    }

    if (current.planId === 'free') {
      return this.api.createCheckoutSession({ plan: planId, billingCycle }).pipe(
        tap((response) => this.redirectTo(response.checkoutUrl)),
        map(() => true),
      );
    }

    const previousTransactionCount = current.transactions.length;

    return this.api.changePlan({ plan: planId, billingCycle }).pipe(
      switchMap(() =>
        timer(1000, 1000).pipe(
          take(10),
          concatMap(() => this.refresh()),
          filter(
            () => (this.subscriptionSignal()?.transactions.length ?? 0) > previousTransactionCount,
          ),
          take(1),
          map(() => void 0),
          defaultIfEmpty(void 0),
        ),
      ),
      map(() => true),
    );
  }

  cancelSubscription(): Observable<void> {
    return this.api.cancelSubscription().pipe(switchMap(() => this.refresh()));
  }

  resumeSubscription(): Observable<void> {
    return this.api.reactivateSubscription().pipe(switchMap(() => this.refresh()));
  }

  openBillingPortal(): Observable<void> {
    return this.api.createPortalSession().pipe(
      tap((response) => this.redirectTo(response.portalUrl)),
      map(() => void 0),
    );
  }

  setAutoRenew(enabled: boolean): Observable<void> {
    return enabled ? this.resumeSubscription() : this.cancelSubscription();
  }

  reset(): void {
    this.plansSignal.set(SUBSCRIPTION_PLANS);
    this.subscriptionSignal.set(null);
    this.usageSignal.set({ ...EMPTY_RESOURCE_USAGE });
    this.loadingSignal.set(false);
    this.errorSignal.set(null);
  }

  private mapSubscription(
    response: SubscriptionResponse,
    transactions: SubscriptionTransactionResponse[],
  ): UserSubscription {
    const planId = this.isValidPlanId(response.plan) ? response.plan : 'free';

    const billingCycle: BillingCycle = response.billingCycle === 'yearly' ? 'yearly' : 'monthly';

    const paymentMethod =
      response.paymentMethodBrand && response.paymentMethodLast4
        ? {
            brand: this.formatCardBrand(response.paymentMethodBrand),
            last4: response.paymentMethodLast4,
            expiryMonth: response.paymentMethodExpMonth ?? 0,
            expiryYear: response.paymentMethodExpYear ?? 0,
            holderName: '',
          }
        : null;

    const currentPeriodStart = this.toDateString(response.currentPeriodStart) ?? '';
    const currentPeriodEnd = this.toDateString(response.currentPeriodEnd) ?? '';

    return {
      planId,
      status: this.mapStatus(response.status),
      billingCycle,
      autoRenew: !response.cancelAtPeriodEnd && planId !== 'free',
      startDate: currentPeriodStart,
      currentPeriodStart,
      currentPeriodEnd,
      nextBillingDate: response.cancelAtPeriodEnd ? null : currentPeriodEnd,
      cancelledAt: this.toDateString(response.canceledAt),
      paymentMethod,
      transactions: transactions.map((transaction) => this.mapTransaction(transaction)),
    };
  }

  private mapTransaction(transaction: SubscriptionTransactionResponse): BillingTransaction {
    const planId =
      transaction.plan && this.isValidPlanId(transaction.plan) ? transaction.plan : 'free';

    const billingCycle: BillingCycle = transaction.billingCycle === 'yearly' ? 'yearly' : 'monthly';

    return {
      id: transaction.stripeInvoiceId,
      date: this.toDateString(transaction.createdAt) ?? '',
      planId,
      billingCycle,
      kind: this.mapTransactionKind(transaction.billingReason),
      amount: transaction.amount / 100,
      currency: transaction.currency.toUpperCase(),
      status: transaction.status.toUpperCase() as BillingTransaction['status'],
    };
  }

  private mapTransactionKind(billingReason: string | null): TransactionKind {
    switch (billingReason) {
      case 'subscription_create':
        return 'INITIAL';
      case 'subscription_update':
        return 'PLAN_UPDATE';
      default:
        return 'RENEWAL';
    }
  }

  private mapStatus(status: string): UserSubscription['status'] {
    switch (status.toLowerCase()) {
      case 'canceled':
      case 'incomplete_expired':
        return 'CANCELED';

      case 'past_due':
      case 'unpaid':
        return 'PAST_DUE' as UserSubscription['status'];

      case 'trialing':
        return 'ACTIVE';

      default:
        return status.toUpperCase() as UserSubscription['status'];
    }
  }

  private formatCardBrand(brand: string): string {
    const normalized = brand.toLowerCase();

    return normalized.charAt(0).toUpperCase() + normalized.slice(1);
  }

  private toDateString(value: string | null): string | null {
    if (!value) {
      return null;
    }

    const datePart = value.slice(0, 10);

    if (!/^\d{4}-\d{2}-\d{2}$/.test(datePart)) {
      return null;
    }

    const date = new Date(`${datePart}T00:00:00`);

    return Number.isNaN(date.getTime()) ? null : datePart;
  }

  private isValidPlanId(value: string): value is SubscriptionPlanId {
    return SUBSCRIPTION_PLANS.some((plan) => plan.id === value);
  }

  private redirectTo(url: string): void {
    window.location.assign(url);
  }
}
