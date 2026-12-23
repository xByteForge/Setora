export type SubscriptionPlanId = 'free' | 'basic' | 'pro' | 'enterprise';

export type BillingCycle = 'monthly' | 'yearly';

export type SubscriptionStatus = 'ACTIVE' | 'CANCELED' | 'TRIALING' | 'PAST_DUE';

export type InvoiceStatus = 'PAID' | 'OPEN' | 'VOID' | 'UNCOLLECTIBLE';

export type UsageResourceKey = 'employees' | 'activeServices' | 'monthlyBookings' | 'businesses';

export interface PlanLimits {
  employees: number;
  activeServices: number;
  monthlyBookings: number;
  businesses: number;
}

export interface SubscriptionPlan {
  id: SubscriptionPlanId;
  nameKey: string;
  descriptionKey: string;
  eligibilityKey: string;
  monthlyPrice: number;
  yearlyPrice: number;
  currency: string;
  popular?: boolean;
  limits: PlanLimits;
  featureKeys: readonly string[];
}

export interface PaymentMethodInfo {
  brand: string;
  last4: string;
  expiryMonth: number;
  expiryYear: number;
  holderName: string;
}

export type TransactionKind =
  'INITIAL' | 'RENEWAL' | 'UPGRADE' | 'DOWNGRADE' | 'CYCLE_SWITCH' | 'PLAN_UPDATE';

export interface BillingTransaction {
  id: string;
  date: string;
  planId: SubscriptionPlanId;
  billingCycle: BillingCycle;
  kind: TransactionKind;
  amount: number;
  currency: string;
  status: InvoiceStatus;
  paymentBrand?: 'Visa' | 'Mastercard';
  paymentLast4?: string;
}

export interface ResourceUsage {
  employees: number;
  activeServices: number;
  monthlyBookings: number;
  businesses: number;
}

export interface UserSubscription {
  planId: SubscriptionPlanId;
  status: SubscriptionStatus;
  billingCycle: BillingCycle;
  autoRenew: boolean;
  startDate: string;
  currentPeriodStart: string;
  currentPeriodEnd: string;
  nextBillingDate: string | null;
  cancelledAt: string | null;
  paymentMethod: PaymentMethodInfo | null;
  transactions: BillingTransaction[];
}

export const SUBSCRIPTION_PLANS: readonly SubscriptionPlan[] = [
  {
    id: 'free',
    nameKey: 'SETTINGS.SUBSCRIPTION.PLANS.FREE.NAME',
    descriptionKey: 'SETTINGS.SUBSCRIPTION.PLANS.FREE.DESC',
    eligibilityKey: 'SETTINGS.SUBSCRIPTION.PLANS.FREE.ELIGIBILITY',
    monthlyPrice: 0,
    yearlyPrice: 0,
    currency: 'RON',
    limits: {
      employees: 2,
      activeServices: 5,
      monthlyBookings: 50,
      businesses: 1,
    },
    featureKeys: [
      'SETTINGS.SUBSCRIPTION.PLANS.FREE.F1',
      'SETTINGS.SUBSCRIPTION.PLANS.FREE.F2',
      'SETTINGS.SUBSCRIPTION.PLANS.FREE.F3',
    ],
  },
  {
    id: 'basic',
    nameKey: 'SETTINGS.SUBSCRIPTION.PLANS.BASIC.NAME',
    descriptionKey: 'SETTINGS.SUBSCRIPTION.PLANS.BASIC.DESC',
    eligibilityKey: 'SETTINGS.SUBSCRIPTION.PLANS.BASIC.ELIGIBILITY',
    monthlyPrice: 99,
    yearlyPrice: 990,
    currency: 'RON',
    limits: {
      employees: 10,
      activeServices: 20,
      monthlyBookings: 500,
      businesses: 2,
    },
    featureKeys: [
      'SETTINGS.SUBSCRIPTION.PLANS.BASIC.F1',
      'SETTINGS.SUBSCRIPTION.PLANS.BASIC.F2',
      'SETTINGS.SUBSCRIPTION.PLANS.BASIC.F3',
    ],
  },
  {
    id: 'pro',
    nameKey: 'SETTINGS.SUBSCRIPTION.PLANS.PRO.NAME',
    descriptionKey: 'SETTINGS.SUBSCRIPTION.PLANS.PRO.DESC',
    eligibilityKey: 'SETTINGS.SUBSCRIPTION.PLANS.PRO.ELIGIBILITY',
    monthlyPrice: 249,
    yearlyPrice: 2490,
    currency: 'RON',
    popular: true,
    limits: {
      employees: 25,
      activeServices: 60,
      monthlyBookings: 2000,
      businesses: 5,
    },
    featureKeys: [
      'SETTINGS.SUBSCRIPTION.PLANS.PRO.F1',
      'SETTINGS.SUBSCRIPTION.PLANS.PRO.F2',
      'SETTINGS.SUBSCRIPTION.PLANS.PRO.F3',
    ],
  },
  {
    id: 'enterprise',
    nameKey: 'SETTINGS.SUBSCRIPTION.PLANS.ENTERPRISE.NAME',
    descriptionKey: 'SETTINGS.SUBSCRIPTION.PLANS.ENTERPRISE.DESC',
    eligibilityKey: 'SETTINGS.SUBSCRIPTION.PLANS.ENTERPRISE.ELIGIBILITY',
    monthlyPrice: 499,
    yearlyPrice: 4990,
    currency: 'RON',
    limits: {
      employees: 100,
      activeServices: 200,
      monthlyBookings: 10000,
      businesses: 20,
    },
    featureKeys: [
      'SETTINGS.SUBSCRIPTION.PLANS.ENTERPRISE.F1',
      'SETTINGS.SUBSCRIPTION.PLANS.ENTERPRISE.F2',
      'SETTINGS.SUBSCRIPTION.PLANS.ENTERPRISE.F3',
    ],
  },
];

export const DEFAULT_RESOURCE_USAGE: ResourceUsage = {
  employees: 18,
  activeServices: 35,
  monthlyBookings: 1240,
  businesses: 1,
};

export function getPlanById(id: SubscriptionPlanId): SubscriptionPlan {
  return SUBSCRIPTION_PLANS.find((plan) => plan.id === id) ?? SUBSCRIPTION_PLANS[0];
}

export function getPlanPrice(plan: SubscriptionPlan, cycle: BillingCycle): number {
  return cycle === 'yearly' ? plan.yearlyPrice : plan.monthlyPrice;
}

export function exceedsPlanLimits(usage: ResourceUsage, plan: SubscriptionPlan): boolean {
  return (
    usage.employees > plan.limits.employees ||
    usage.activeServices > plan.limits.activeServices ||
    usage.monthlyBookings > plan.limits.monthlyBookings ||
    usage.businesses > plan.limits.businesses
  );
}
