import { computed, inject, Injectable, signal } from '@angular/core';
import { Observable, forkJoin, of } from 'rxjs';
import { finalize, map, switchMap, tap } from 'rxjs/operators';
import {
  BillingCycle,
  BillingTransaction,
  DEFAULT_RESOURCE_USAGE,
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
import {
  SubscriptionApi,
  SubscriptionResponse,
  SubscriptionTransactionResponse,
} from '../api/subscription.api';

@Injectable({ providedIn: 'root' })
export class SubscriptionService {
  private readonly api = inject(SubscriptionApi);

  private loadedUserId: number | null = null;

  private readonly subscriptionSignal = signal<UserSubscription | null>(null);
  private readonly usageSignal = signal<ResourceUsage>({
    ...DEFAULT_RESOURCE_USAGE,
  });
  private readonly loadingSignal = signal(false);
  private readonly errorSignal = signal<string | null>(null);

  readonly plans: readonly SubscriptionPlan[] = SUBSCRIPTION_PLANS;
  readonly subscription = this.subscriptionSignal.asReadonly();
  readonly usage = this.usageSignal.asReadonly();
  readonly loading = this.loadingSignal.asReadonly();
  readonly error = this.errorSignal.asReadonly();

  readonly currentPlan = computed<SubscriptionPlan>(() =>
    getPlanById(this.subscriptionSignal()?.planId ?? 'free'),
  );

  readonly currentPrice = computed<number>(() => {
    const sub = this.subscriptionSignal();

    if (!sub || sub.planId === 'free') {
      return 0;
    }

    return getPlanPrice(this.currentPlan(), sub.billingCycle);
  });

  loadForUser(user: User): void {
    if (this.loadedUserId === user.id && this.subscriptionSignal() !== null) {
      return;
    }

    this.loadedUserId = user.id;
    this.subscriptionSignal.set(null);

    this.refresh().subscribe({
      error: (error: unknown) => {
        console.error('Failed to load subscription data:', error);
      },
    });
  }

  refresh(): Observable<void> {
    this.loadingSignal.set(true);
    this.errorSignal.set(null);

    return forkJoin({
      subscription: this.api.getMySubscription(),
      transactions: this.api.getTransactions(),
    }).pipe(
      tap(({ subscription, transactions }) => {
        this.subscriptionSignal.set(this.mapSubscription(subscription, transactions));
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

    const nextPlan = getPlanById(planId);
    const activeUsage = usageOverride ?? this.usageSignal();

    if (exceedsPlanLimits(activeUsage, nextPlan)) {
      return of(false);
    }

    if (planId === current.planId && billingCycle === current.billingCycle) {
      return of(false);
    }

    if (planId === 'free') {
      return this.cancelSubscription().pipe(map(() => true));
    }

    if (current.planId === 'free') {
      return this.api
        .createCheckoutSession({
          plan: planId,
          billingCycle,
        })
        .pipe(
          tap((response) => this.redirectTo(response.checkoutUrl)),
          map(() => true),
        );
    }

    return this.openBillingPortal().pipe(map(() => true));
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
    this.loadedUserId = null;
    this.subscriptionSignal.set(null);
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
      transactions: transactions.map((transaction) =>
        this.mapTransaction(transaction, planId, billingCycle),
      ),
    };
  }

  private mapTransaction(
    transaction: SubscriptionTransactionResponse,
    planId: SubscriptionPlanId,
    billingCycle: BillingCycle,
  ): BillingTransaction {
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
        return 'UPGRADE';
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
        // Your current model does not define TRIALING.
        // Map it to ACTIVE until the model is expanded.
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
