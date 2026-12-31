import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import {
  SubscriptionApi,
  SubscriptionPlanPricesResponse,
  SubscriptionResponse,
  SubscriptionUsageResponse,
} from '../api/subscription.api';
import { EMPTY_RESOURCE_USAGE, SUBSCRIPTION_PLANS } from '../models/subscription.model';
import { SubscriptionService } from './subscription.service';

const MOCK_PLANS: SubscriptionPlanPricesResponse[] = SUBSCRIPTION_PLANS.map((plan) => ({
  id: plan.id,
  monthlyPrice: plan.monthlyPrice,
  yearlyPrice: plan.yearlyPrice,
  currency: plan.currency,
  limits: plan.id === 'basic' ? { ...plan.limits, employees: 12 } : { ...plan.limits },
}));

const MOCK_SUBSCRIPTION: SubscriptionResponse = {
  plan: 'pro',
  billingCycle: 'monthly',
  status: 'active',
  currentPeriodStart: '2026-04-01T00:00:00Z',
  currentPeriodEnd: '2026-05-01T00:00:00Z',
  cancelAtPeriodEnd: false,
  canceledAt: null,
  paymentMethodBrand: 'visa',
  paymentMethodLast4: '4242',
  paymentMethodExpMonth: 12,
  paymentMethodExpYear: 2029,
};

const MOCK_USAGE: SubscriptionUsageResponse = {
  plan: 'pro',
  usage: { employees: 12, activeServices: 25, monthlyBookings: 600, businesses: 3 },
  limits: { employees: 25, activeServices: 60, monthlyBookings: 2000, businesses: 5 },
};

describe('SubscriptionService', () => {
  let service: SubscriptionService;
  let apiMock: {
    getPlans: ReturnType<typeof vi.fn>;
    getMySubscription: ReturnType<typeof vi.fn>;
    getTransactions: ReturnType<typeof vi.fn>;
    getUsage: ReturnType<typeof vi.fn>;
    changePlan: ReturnType<typeof vi.fn>;
    cancelSubscription: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    apiMock = {
      getPlans: vi.fn(() => of(MOCK_PLANS)),
      getMySubscription: vi.fn(() => of(MOCK_SUBSCRIPTION)),
      getTransactions: vi.fn(() => of([])),
      getUsage: vi.fn(() => of(MOCK_USAGE)),
      changePlan: vi.fn(() => of(void 0)),
      cancelSubscription: vi.fn(() => of(void 0)),
    };

    TestBed.configureTestingModule({
      providers: [{ provide: SubscriptionApi, useValue: apiMock }],
    });

    service = TestBed.inject(SubscriptionService);
    service.loadForUser();
  });

  it('merges backend plan limits and loads usage from the API', () => {
    expect(service.subscription()?.planId).toBe('pro');
    expect(service.usage()).toEqual(MOCK_USAGE.usage);
    expect(service.getPlan('free').limits).toEqual(MOCK_PLANS[0].limits);
    expect(service.getPlan('basic').limits).toEqual(MOCK_PLANS[1].limits);
    expect(service.currentPlan().limits).toEqual(MOCK_PLANS[2].limits);
  });

  it('blocks downgrading when current usage exceeds target plan limits', () => {
    let result: boolean | undefined;

    service.changePlan('basic', 'monthly').subscribe((changed) => {
      result = changed;
    });

    expect(result).toBe(false);
    expect(apiMock.changePlan).not.toHaveBeenCalled();
  });

  it('clears subscription and usage state on reset', () => {
    expect(service.usage()).toEqual(MOCK_USAGE.usage);

    service.reset();

    expect(service.subscription()).toBeNull();
    expect(service.usage()).toEqual(EMPTY_RESOURCE_USAGE);
  });
});
