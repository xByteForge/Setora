import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { RouterLink } from '@angular/router';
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
  LucidePencil,
  LucideReceiptText,
  LucideRefreshCw,
  LucideRotateCcw,
  LucideShieldCheck,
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
  getPlanById,
  getPlanPrice,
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

function parseIsoDate(iso: string): Date {
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(y, (m || 1) - 1, d || 1);
}

function detectCardBrand(digits: string): 'Visa' | 'Mastercard' | null {
  if (digits.startsWith('4')) return 'Visa';
  if (digits.startsWith('5') || digits.startsWith('2')) return 'Mastercard';
  return null;
}

function trimmedHolderNameValidator(control: AbstractControl): ValidationErrors | null {
  const trimmed = String(control.value ?? '').trim();
  if (!trimmed) return { required: true };
  if (trimmed.length < 2) return { minlength: true };
  if (trimmed.length > 80) return { maxlength: true };
  return null;
}

function cardNumberValidator(control: AbstractControl): ValidationErrors | null {
  const digits = String(control.value ?? '').replace(/\D/g, '');
  if (!digits) return { required: true };
  if (!detectCardBrand(digits)) return { unsupportedBrand: true };
  return digits.length === 16 ? null : { cardLength: true };
}

function cardExpiryValidator(control: AbstractControl): ValidationErrors | null {
  const raw = String(control.value ?? '').trim();
  if (!raw) return { required: true };
  const match = /^(\d{2})\/(\d{2})$/.exec(raw);
  if (!match) return { expiryFormat: true };

  const month = Number(match[1]);
  const year = 2000 + Number(match[2]);
  if (month < 1 || month > 12) return { expiryFormat: true };

  const now = new Date();
  const currentYear = now.getFullYear();
  const currentMonth = now.getMonth() + 1;
  if (year < currentYear || (year === currentYear && month < currentMonth)) {
    return { expired: true };
  }
  return null;
}

@Component({
  selector: 'app-subscription-management',
  imports: [
    RouterLink,
    ReactiveFormsModule,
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
    LucidePencil,
    LucideReceiptText,
    LucideRefreshCw,
    LucideRotateCcw,
    LucideShieldCheck,
    LucideStore,
    LucideUsers,
  ],
  templateUrl: './subscription-management.component.html',
  styleUrls: ['../../settings-shared.css', './subscription-management.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SubscriptionManagementComponent {
  private readonly subscriptionService = inject(SubscriptionService);
  private readonly businessService = inject(BusinessService);
  private readonly language = inject(LanguageService);
  private readonly toast = inject(ToastService);
  private readonly fb = inject(FormBuilder);

  readonly user = input.required<User>();

  readonly plans = this.subscriptionService.plans;
  readonly subscription = this.subscriptionService.subscription;
  readonly currentPlan = this.subscriptionService.currentPlan;
  readonly currentPrice = this.subscriptionService.currentPrice;
  readonly usage = this.subscriptionService.usage;

  readonly ownedCount = this.businessService.ownedCount;
  readonly loadingBusinessStatus = computed(() => this.ownedCount() === null);
  readonly hasBusiness = this.businessService.hasOwnedBusinesses;

  readonly changePlanModalOpen = signal(false);
  readonly cancelModalOpen = signal(false);
  readonly paymentModalOpen = signal(false);
  readonly selectedCycle = signal<BillingCycle>('monthly');
  readonly selectedPlanId = signal<SubscriptionPlanId>('enterprise');
  readonly cardDigitsPreview = signal('');

  readonly paymentForm = this.fb.nonNullable.group({
    holderName: ['', [trimmedHolderNameValidator]],
    cardNumber: ['', [cardNumberValidator]],
    expiry: ['', [cardExpiryValidator]],
    cvc: ['', [Validators.required, Validators.pattern(/^\d{3,4}$/)]],
  });

  readonly detectedCardBrand = computed<'Visa' | 'Mastercard' | null>(() =>
    detectCardBrand(this.cardDigitsPreview()),
  );

  private readonly locale = computed(() =>
    this.language.currentLang() === 'ro' ? 'ro-RO' : 'en-US',
  );

  readonly isActive = computed(() => this.subscription()?.status === 'ACTIVE');
  readonly isCancelled = computed(() => this.subscription()?.status === 'CANCELLED');
  readonly isFreePlan = computed(() => this.subscription()?.planId === 'free');
  readonly canCancel = computed(() => this.isActive() && !this.isFreePlan());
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
    const u = this.usage();
    const limits = this.currentPlan().limits;

    const specs: { key: UsageResourceKey; labelKey: string; used: number; limit: number }[] = [
      {
        key: 'employees',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.EMPLOYEES',
        used: u.employees,
        limit: limits.employees,
      },
      {
        key: 'activeServices',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.ACTIVE_SERVICES',
        used: u.activeServices,
        limit: limits.activeServices,
      },
      {
        key: 'monthlyBookings',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.MONTHLY_BOOKINGS',
        used: u.monthlyBookings,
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
    this.usageMetrics().some((m) => m.status === 'warning' || m.status === 'exceeded'),
  );

  readonly selectedPlan = computed<SubscriptionPlan>(() => getPlanById(this.selectedPlanId()));

  readonly selectedPlanPrice = computed(() =>
    getPlanPrice(this.selectedPlan(), this.selectedCycle()),
  );

  readonly changeDirection = computed<PlanChangeDirection>(() => {
    const sub = this.subscription();
    if (!sub) return 'same';

    const targetId = this.selectedPlanId();
    const targetCycle = this.selectedCycle();

    if (sub.planId === targetId && (targetId === 'free' || sub.billingCycle === targetCycle)) {
      return 'same';
    }
    if (sub.planId === targetId) {
      return 'cycle';
    }

    const currentPlan = getPlanById(sub.planId);
    const targetPlan = getPlanById(targetId);
    return targetPlan.monthlyPrice > currentPlan.monthlyPrice ? 'upgrade' : 'downgrade';
  });

  readonly downgradeViolations = computed<PlanLimitViolation[]>(() => {
    const plan = this.selectedPlan();
    const u = this.effectiveUsage();
    const violations: PlanLimitViolation[] = [];

    if (u.employees > plan.limits.employees) {
      violations.push({
        key: 'employees',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.EMPLOYEES',
        used: u.employees,
        limit: plan.limits.employees,
      });
    }
    if (u.activeServices > plan.limits.activeServices) {
      violations.push({
        key: 'activeServices',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.ACTIVE_SERVICES',
        used: u.activeServices,
        limit: plan.limits.activeServices,
      });
    }
    if (u.monthlyBookings > plan.limits.monthlyBookings) {
      violations.push({
        key: 'monthlyBookings',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.MONTHLY_BOOKINGS',
        used: u.monthlyBookings,
        limit: plan.limits.monthlyBookings,
      });
    }
    if (u.businesses > plan.limits.businesses) {
      violations.push({
        key: 'businesses',
        labelKey: 'SETTINGS.SUBSCRIPTION.USAGE.BUSINESSES',
        used: u.businesses,
        limit: plan.limits.businesses,
      });
    }

    return violations;
  });

  readonly canConfirmPlanChange = computed(
    () => this.changeDirection() !== 'same' && this.downgradeViolations().length === 0,
  );

  constructor() {
    effect((onCleanup) => {
      const currentUser = this.user();
      this.subscriptionService.loadForUser(currentUser);
      const sub = this.businessService.ensureOwnedStatus(currentUser.id).subscribe();
      onCleanup(() => sub.unsubscribe());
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
    const direction = this.changeDirection();
    if (direction === 'same') return;

    if (this.downgradeViolations().length > 0) {
      this.toast.show('SETTINGS.SUBSCRIPTION.TOAST.DOWNGRADE_BLOCKED', 'danger');
      return;
    }

    const updated = this.subscriptionService.changePlan(
      this.selectedPlanId(),
      this.selectedCycle(),
      this.effectiveUsage(),
    );
    if (!updated) {
      this.toast.show('SETTINGS.SUBSCRIPTION.TOAST.DOWNGRADE_BLOCKED', 'danger');
      return;
    }

    this.changePlanModalOpen.set(false);

    const toastKey =
      direction === 'upgrade'
        ? 'SETTINGS.SUBSCRIPTION.TOAST.UPGRADED'
        : direction === 'downgrade'
          ? 'SETTINGS.SUBSCRIPTION.TOAST.DOWNGRADED'
          : 'SETTINGS.SUBSCRIPTION.TOAST.CYCLE_SWITCHED';
    this.toast.show(toastKey, 'success');
  }

  openCancelModal(): void {
    if (!this.canCancel()) return;
    this.cancelModalOpen.set(true);
  }

  closeCancelModal(): void {
    this.cancelModalOpen.set(false);
  }

  confirmCancelSubscription(): void {
    this.subscriptionService.cancelSubscription();
    this.cancelModalOpen.set(false);
    this.toast.show('SETTINGS.SUBSCRIPTION.TOAST.CANCELLED', 'danger');
  }

  resumeSubscription(): void {
    this.subscriptionService.resumeSubscription();
    this.toast.show('SETTINGS.SUBSCRIPTION.TOAST.RESUMED', 'success');
  }

  toggleAutoRenew(): void {
    const sub = this.subscription();
    if (!sub || !this.canManageAutoRenew()) return;

    const nextState = !sub.autoRenew;
    this.subscriptionService.setAutoRenew(nextState);
    this.toast.show(
      nextState
        ? 'SETTINGS.SUBSCRIPTION.TOAST.AUTORENEW_ON'
        : 'SETTINGS.SUBSCRIPTION.TOAST.AUTORENEW_OFF',
      'success',
    );
  }

  openPaymentModal(): void {
    const u = this.user();
    const existing = this.subscription()?.paymentMethod;
    const defaultName = existing?.holderName || `${u.firstName} ${u.lastName}`.trim() || u.username;

    this.paymentForm.reset({
      holderName: defaultName,
      cardNumber: '',
      expiry: '',
      cvc: '',
    });
    this.cardDigitsPreview.set('');
    this.paymentModalOpen.set(true);
  }

  closePaymentModal(): void {
    this.paymentModalOpen.set(false);
  }

  onCardNumberInput(event: Event): void {
    const inputEl = event.target as HTMLInputElement;
    const digits = inputEl.value.replace(/\D/g, '').slice(0, 16);
    const formatted = digits.replace(/(\d{4})(?=\d)/g, '$1 ');
    this.cardDigitsPreview.set(digits);
    this.paymentForm.controls.cardNumber.setValue(formatted, { emitEvent: false });
    inputEl.value = formatted;
  }

  onExpiryInput(event: Event): void {
    const inputEl = event.target as HTMLInputElement;
    const digits = inputEl.value.replace(/\D/g, '').slice(0, 4);
    const formatted = digits.length > 2 ? `${digits.slice(0, 2)}/${digits.slice(2)}` : digits;
    this.paymentForm.controls.expiry.setValue(formatted, { emitEvent: false });
    inputEl.value = formatted;
  }

  onCvcInput(event: Event): void {
    const inputEl = event.target as HTMLInputElement;
    const digits = inputEl.value.replace(/\D/g, '').slice(0, 4);
    this.paymentForm.controls.cvc.setValue(digits, { emitEvent: false });
    inputEl.value = digits;
  }

  savePaymentMethod(): void {
    if (this.paymentForm.invalid) {
      this.paymentForm.markAllAsTouched();
      return;
    }

    const raw = this.paymentForm.getRawValue();
    const digits = raw.cardNumber.replace(/\D/g, '');
    const brand = detectCardBrand(digits);
    if (!brand) {
      this.paymentForm.controls.cardNumber.markAsTouched();
      return;
    }
    const [monthStr, yearStr] = raw.expiry.split('/');

    this.subscriptionService.updatePaymentMethod({
      brand,
      last4: digits.slice(-4),
      expiryMonth: Number(monthStr),
      expiryYear: 2000 + Number(yearStr),
      holderName: raw.holderName.trim(),
    });

    this.paymentModalOpen.set(false);
    this.toast.show('SETTINGS.SUBSCRIPTION.TOAST.PAYMENT_UPDATED', 'success');
  }

  isCurrentSelection(plan: SubscriptionPlan): boolean {
    const sub = this.subscription();
    if (!sub || sub.planId !== plan.id) return false;
    return plan.id === 'free' || sub.billingCycle === this.selectedCycle();
  }

  isPlanBlocked(plan: SubscriptionPlan): boolean {
    return !this.isCurrentSelection(plan) && exceedsPlanLimits(this.effectiveUsage(), plan);
  }

  planPriceForSelectedCycle(plan: SubscriptionPlan): number {
    return getPlanPrice(plan, this.selectedCycle());
  }

  planMonthlyEquivalent(plan: SubscriptionPlan): number {
    return Math.round(plan.yearlyPrice / 12);
  }

  planActionLabelKey(plan: SubscriptionPlan): string {
    const sub = this.subscription();
    if (!sub) return 'SETTINGS.SUBSCRIPTION.MODAL.SELECT';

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

    const current = getPlanById(sub.planId);
    return plan.monthlyPrice > current.monthlyPrice
      ? 'SETTINGS.SUBSCRIPTION.MODAL.UPGRADE'
      : 'SETTINGS.SUBSCRIPTION.MODAL.DOWNGRADE';
  }

  formatDate(isoDate: string): string {
    const date = parseIsoDate(isoDate);
    return new Intl.DateTimeFormat(this.locale(), {
      year: 'numeric',
      month: 'short',
      day: 'numeric',
    }).format(date);
  }

  formatDateRange(startIso: string, endIso: string): string {
    return `${this.formatDate(startIso)} – ${this.formatDate(endIso)}`;
  }

  formatPrice(amount: number, currency = 'RON'): string {
    const formatted = new Intl.NumberFormat(this.locale(), {
      maximumFractionDigits: 0,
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
    return getPlanById(tx.planId).nameKey;
  }

  getTransactionKindKey(tx: BillingTransaction): string {
    return `SETTINGS.SUBSCRIPTION.HISTORY.KIND.${tx.kind}`;
  }
}
