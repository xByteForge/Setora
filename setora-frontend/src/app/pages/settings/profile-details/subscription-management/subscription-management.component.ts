import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import {
  LucideArrowLeftRight,
  LucideBriefcase,
  LucideCalendarCheck,
  LucideCalendarClock,
  LucideCalendarRange,
  LucideCheck,
  LucideCircleCheck,
  LucideCircleX,
  LucideCreditCard,
  LucideCrown,
  LucideReceiptText,
  LucideRefreshCw,
  LucideRotateCcw,
  LucideStore,
  LucideUsers,
} from '@lucide/angular';
import { ModalComponent } from '../../../../core/layout/modal/modal.component';
import {
  BillingCycle,
  BillingTransaction,
  ResourceUsage,
  SubscriptionPlan,
  SubscriptionPlanId,
  UsageResourceKey,
  exceedsPlanLimits,
} from '../../../../core/models/subscription.model';
import { User } from '../../../../core/models/user.model';
import { BusinessService } from '../../../../core/services/business.service';
import { LanguageService } from '../../../../core/services/language.service';
import { SubscriptionService } from '../../../../core/services/subscription.service';
import { ToastService } from '../../../../core/services/toast.service';

export type UsageStatus = 'normal' | 'warning' | 'exceeded';

export interface UsageMetricView {
  key: UsageResourceKey;
  labelKey: string;
  used: number;
  limit: number;
  percent: number;
  barPercent: number;
  remaining: number;
  overBy: number;
  status: UsageStatus;
}

export type PlanChangeDirection = 'same' | 'upgrade' | 'downgrade' | 'cycle';

export interface PlanLimitViolation {
  key: UsageResourceKey;
  labelKey: string;
  used: number;
  limit: number;
}

@Component({
  selector: 'app-subscription-management',
  imports: [
    TranslocoModule,
    ModalComponent,
    LucideArrowLeftRight,
    LucideBriefcase,
    LucideCalendarCheck,
    LucideCalendarClock,
    LucideCalendarRange,
    LucideCheck,
    LucideCircleCheck,
    LucideCircleX,
    LucideCreditCard,
    LucideCrown,
    LucideReceiptText,
    LucideRefreshCw,
    LucideRotateCcw,
    LucideStore,
    LucideUsers,
  ],
  templateUrl: './subscription-management.component.html',
  styleUrls: ['../../settings-shared.css', './subscription-management.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SubscriptionManagementComponent {
  readonly subscriptionService = inject(SubscriptionService);
  private readonly businessService = inject(BusinessService);
  private readonly language = inject(LanguageService);
  private readonly toast = inject(ToastService);

  readonly user = input.required<User>();

  readonly plans = this.subscriptionService.plans;
  readonly subscription = this.subscriptionService.subscription;
  readonly currentPlan = this.subscriptionService.currentPlan;
  readonly currentPrice = this.subscriptionService.currentPrice;
  readonly usage = this.subscriptionService.usage;
  readonly loading = this.subscriptionService.loading;
  readonly error = this.subscriptionService.error;

  readonly ownedCount = this.businessService.ownedCount;

  readonly loadingBusinessStatus = computed(() => this.ownedCount() === null);

  readonly hasBusiness = this.businessService.hasOwnedBusinesses;

  readonly changePlanModalOpen = signal(false);
  readonly cancelModalOpen = signal(false);
  readonly selectedCycle = signal<BillingCycle>('monthly');
  readonly selectedPlanId = signal<SubscriptionPlanId>('free');
  readonly actionLoading = signal(false);

  private readonly locale = computed(() =>
    this.language.currentLang() === 'ro' ? 'ro-RO' : 'en-US',
  );

  readonly isActive = computed(() => this.subscription()?.status === 'ACTIVE');

  readonly isCancelled = computed(() => this.subscription()?.status === 'CANCELED');

  readonly isFreePlan = computed(() => this.subscription()?.planId === 'free');

  readonly isCancellationScheduled = computed(() => {
    const sub = this.subscription();

    return !!sub && !this.isFreePlan() && this.isActive() && !sub.autoRenew;
  });

  readonly canCancel = computed(
    () => this.isActive() && !this.isFreePlan() && !this.isCancellationScheduled(),
  );

  readonly canManageAutoRenew = computed(() => this.isActive() && !this.isFreePlan());

  readonly effectiveBusinessesCount = computed(() => {
    const owned = this.ownedCount();

    return owned !== null && owned > 0 ? owned : this.usage().businesses;
  });

  readonly effectiveUsage = computed<ResourceUsage>(() => ({
    ...this.usage(),
    businesses: this.effectiveBusinessesCount(),
  }));

  readonly usageMetrics = computed<UsageMetricView[]>(() => {
    const usage = this.usage();
    const limits = this.currentPlan().limits;

    const specs: {
      key: UsageResourceKey;
      labelKey: string;
      used: number;
      limit: number;
    }[] = [
      {
        key: 'employees',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.EMPLOYEES',
        used: usage.employees,
        limit: limits.employees,
      },
      {
        key: 'activeServices',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.ACTIVE_SERVICES',
        used: usage.activeServices,
        limit: limits.activeServices,
      },
      {
        key: 'monthlyBookings',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.MONTHLY_BOOKINGS',
        used: usage.monthlyBookings,
        limit: limits.monthlyBookings,
      },
      {
        key: 'businesses',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.BUSINESSES',
        used: this.effectiveBusinessesCount(),
        limit: limits.businesses,
      },
    ];

    return specs.map((item) => {
      const ratio = item.limit > 0 ? item.used / item.limit : 1;
      const percent = Math.round(ratio * 100);
      const barPercent = Math.min(100, Math.max(0, percent));
      const remaining = Math.max(0, item.limit - item.used);
      const overBy = Math.max(0, item.used - item.limit);

      let status: UsageStatus = 'normal';

      if (item.used > item.limit || percent >= 100) {
        status = 'exceeded';
      } else if (percent >= 80) {
        status = 'warning';
      }

      return {
        ...item,
        percent,
        barPercent,
        remaining,
        overBy,
        status,
      };
    });
  });

  readonly hasHighUsage = computed(() =>
    this.usageMetrics().some(
      (metric) => metric.status === 'warning' || metric.status === 'exceeded',
    ),
  );

  readonly selectedPlan = computed<SubscriptionPlan>(() =>
    this.subscriptionService.getPlan(this.selectedPlanId()),
  );

  readonly selectedPlanPrice = computed(() =>
    this.subscriptionService.getPlanPrice(this.selectedPlan(), this.selectedCycle()),
  );

  readonly changeDirection = computed<PlanChangeDirection>(() => {
    const sub = this.subscription();

    if (!sub) {
      return 'same';
    }

    const targetId = this.selectedPlanId();
    const targetCycle = this.selectedCycle();

    if (sub.planId === targetId && (targetId === 'free' || sub.billingCycle === targetCycle)) {
      return 'same';
    }

    if (sub.planId === targetId) {
      return 'cycle';
    }

    return this.getPlanRank(targetId) > this.getPlanRank(sub.planId) ? 'upgrade' : 'downgrade';
  });

  readonly downgradeViolations = computed<PlanLimitViolation[]>(() => {
    if (this.changeDirection() !== 'downgrade') {
      return [];
    }

    return this.getPlanLimitViolations(this.selectedPlan());
  });

  readonly planLimitWarnings = computed<PlanLimitViolation[]>(() => {
    if (this.changeDirection() !== 'upgrade') {
      return [];
    }

    return this.getPlanLimitViolations(this.selectedPlan());
  });

  readonly canConfirmPlanChange = computed(() => {
    const direction = this.changeDirection();

    return (
      direction !== 'same' &&
      (direction !== 'downgrade' || this.downgradeViolations().length === 0) &&
      !this.actionLoading()
    );
  });

  constructor() {
    effect((onCleanup) => {
      const currentUser = this.user();

      this.subscriptionService.loadForUser();

      const request = this.businessService.ensureOwnedStatus(currentUser.id).subscribe();

      onCleanup(() => request.unsubscribe());
    });
  }

  openChangePlanModal(): void {
    const sub = this.subscription();

    if (sub) {
      this.selectedPlanId.set(sub.planId);
      this.selectedCycle.set(sub.billingCycle);
    }

    this.changePlanModalOpen.set(true);
  }

  closeChangePlanModal(): void {
    this.changePlanModalOpen.set(false);
  }

  setSelectedCycle(cycle: BillingCycle): void {
    this.selectedCycle.set(cycle);
  }

  selectPlan(planId: SubscriptionPlanId): void {
    this.selectedPlanId.set(planId);
  }

  confirmPlanChange(): void {
    if (!this.canConfirmPlanChange()) {
      return;
    }

    const targetPlan = this.selectedPlanId();

    this.actionLoading.set(true);

    this.subscriptionService
      .changePlan(targetPlan, this.selectedCycle(), this.effectiveUsage())
      .subscribe({
        next: (success) => {
          this.actionLoading.set(false);

          if (!success) {
            this.toast.show('SETTINGS.SUBSCRIPTION.TOAST.DOWNGRADE_BLOCKED', 'danger');
            return;
          }

          this.changePlanModalOpen.set(false);

          if (targetPlan === 'free') {
            this.toast.show('SETTINGS.SUBSCRIPTION.TOAST.CANCELLED', 'success');
          }
        },
        error: (error: unknown) => {
          this.actionLoading.set(false);
          this.showRequestError(error);
        },
      });
  }

  openCancelModal(): void {
    if (!this.canCancel()) {
      return;
    }

    this.cancelModalOpen.set(true);
  }

  closeCancelModal(): void {
    this.cancelModalOpen.set(false);
  }

  confirmCancelSubscription(): void {
    if (this.actionLoading()) {
      return;
    }

    this.actionLoading.set(true);

    this.subscriptionService.cancelSubscription().subscribe({
      next: () => {
        this.actionLoading.set(false);
        this.cancelModalOpen.set(false);

        this.toast.show('SETTINGS.SUBSCRIPTION.TOAST.CANCELLED', 'success');
      },
      error: (error: unknown) => {
        this.actionLoading.set(false);
        this.showRequestError(error);
      },
    });
  }

  resumeSubscription(): void {
    if (this.actionLoading()) {
      return;
    }

    this.actionLoading.set(true);

    this.subscriptionService.resumeSubscription().subscribe({
      next: () => {
        this.actionLoading.set(false);

        this.toast.show('SETTINGS.SUBSCRIPTION.TOAST.RESUMED', 'success');
      },
      error: (error: unknown) => {
        this.actionLoading.set(false);
        this.showRequestError(error);
      },
    });
  }

  toggleAutoRenew(): void {
    const sub = this.subscription();

    if (!sub || !this.canManageAutoRenew() || this.actionLoading()) {
      return;
    }

    const nextState = !sub.autoRenew;

    this.actionLoading.set(true);

    this.subscriptionService.setAutoRenew(nextState).subscribe({
      next: () => {
        this.actionLoading.set(false);

        this.toast.show(
          nextState
            ? 'SETTINGS.SUBSCRIPTION.TOAST.AUTORENEW_ON'
            : 'SETTINGS.SUBSCRIPTION.TOAST.AUTORENEW_OFF',
          'success',
        );
      },
      error: (error: unknown) => {
        this.actionLoading.set(false);
        this.showRequestError(error);
      },
    });
  }

  managePaymentMethod(): void {
    if (this.actionLoading()) {
      return;
    }

    this.actionLoading.set(true);

    this.subscriptionService.openBillingPortal().subscribe({
      next: () => this.actionLoading.set(false),
      error: (error: unknown) => {
        this.actionLoading.set(false);
        this.showRequestError(error);
      },
    });
  }

  isCurrentSelection(plan: SubscriptionPlan): boolean {
    const sub = this.subscription();

    if (!sub || sub.planId !== plan.id) {
      return false;
    }

    return plan.id === 'free' || sub.billingCycle === this.selectedCycle();
  }

  isPlanBlocked(plan: SubscriptionPlan): boolean {
    const currentPlanId = this.subscriptionService.subscription()?.planId ?? 'free';

    const isDowngrade = this.getPlanRank(plan.id) < this.getPlanRank(currentPlanId);

    return (
      !this.isCurrentSelection(plan) &&
      isDowngrade &&
      exceedsPlanLimits(this.effectiveUsage(), plan)
    );
  }

  planPriceForSelectedCycle(plan: SubscriptionPlan): number {
    return this.subscriptionService.getPlanPrice(plan, this.selectedCycle());
  }

  planMonthlyEquivalent(plan: SubscriptionPlan): number {
    return Math.round(plan.yearlyPrice / 12);
  }

  planActionLabelKey(plan: SubscriptionPlan): string {
    const sub = this.subscription();

    if (!sub) {
      return 'SETTINGS.SUBSCRIPTION.MODAL.SELECT';
    }

    if (this.isCurrentSelection(plan)) {
      return 'SETTINGS.SUBSCRIPTION.MODAL.CURRENT_BADGE';
    }

    if (this.isPlanBlocked(plan)) {
      return 'SETTINGS.SUBSCRIPTION.MODAL.CANNOT_DOWNGRADE';
    }

    if (sub.planId === plan.id) {
      return this.selectedCycle() === 'yearly'
        ? 'SETTINGS.SUBSCRIPTION.MODAL.SWITCH_YEARLY'
        : 'SETTINGS.SUBSCRIPTION.MODAL.SWITCH_MONTHLY';
    }

    return this.getPlanRank(plan.id) > this.getPlanRank(sub.planId)
      ? 'SETTINGS.SUBSCRIPTION.MODAL.UPGRADE'
      : 'SETTINGS.SUBSCRIPTION.MODAL.DOWNGRADE';
  }

  formatDate(isoDate: string | null): string {
    if (!isoDate) {
      return '—';
    }

    const datePart = isoDate.slice(0, 10);
    const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(datePart);

    if (!match) {
      return '—';
    }

    const date = new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));

    if (Number.isNaN(date.getTime())) {
      return '—';
    }

    return new Intl.DateTimeFormat(this.locale(), {
      year: 'numeric',
      month: 'short',
      day: 'numeric',
    }).format(date);
  }

  formatDateRange(startIso: string | null, endIso: string | null): string {
    if (!startIso || !endIso) {
      return '—';
    }

    return `${this.formatDate(startIso)} – ${this.formatDate(endIso)}`;
  }

  formatPrice(amount: number, currency = 'RON'): string {
    const formatted = new Intl.NumberFormat(this.locale(), {
      maximumFractionDigits: 2,
    }).format(amount);

    return `${formatted} ${currency}`;
  }

  formatNumber(value: number): string {
    return new Intl.NumberFormat(this.locale()).format(value);
  }

  formatExpiry(month: number, year: number): string {
    return `${String(month).padStart(2, '0')}/${year}`;
  }

  getTransactionPlanNameKey(tx: BillingTransaction): string {
    return this.subscriptionService.getPlan(tx.planId).nameKey;
  }

  getTransactionKindKey(tx: BillingTransaction): string {
    return `SETTINGS.SUBSCRIPTION.HISTORY.KIND.${tx.kind}`;
  }

  private getPlanRank(planId: SubscriptionPlanId): number {
    const planOrder: SubscriptionPlanId[] = ['free', 'basic', 'pro', 'enterprise'];

    return planOrder.indexOf(planId);
  }

  private getPlanLimitViolations(plan: SubscriptionPlan): PlanLimitViolation[] {
    const usage = this.effectiveUsage();
    const violations: PlanLimitViolation[] = [];

    if (usage.employees > plan.limits.employees) {
      violations.push({
        key: 'employees',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.EMPLOYEES',
        used: usage.employees,
        limit: plan.limits.employees,
      });
    }

    if (usage.activeServices > plan.limits.activeServices) {
      violations.push({
        key: 'activeServices',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.ACTIVE_SERVICES',
        used: usage.activeServices,
        limit: plan.limits.activeServices,
      });
    }

    if (usage.monthlyBookings > plan.limits.monthlyBookings) {
      violations.push({
        key: 'monthlyBookings',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.MONTHLY_BOOKINGS',
        used: usage.monthlyBookings,
        limit: plan.limits.monthlyBookings,
      });
    }

    if (usage.businesses > plan.limits.businesses) {
      violations.push({
        key: 'businesses',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.BUSINESSES',
        used: usage.businesses,
        limit: plan.limits.businesses,
      });
    }

    return violations;
  }

  private showRequestError(error: unknown): void {
    console.error('Subscription action failed:', error);

    const message =
      error instanceof Error ? error.message : 'The subscription request failed. Please try again.';

    this.toast.show(message, 'danger');
  }
}
