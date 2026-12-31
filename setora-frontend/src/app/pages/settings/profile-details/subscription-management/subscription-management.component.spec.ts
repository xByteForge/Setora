import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideTransloco, TranslocoLoader } from '@ngneat/transloco';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import en from '../../../../../assets/i18n/en.json';
import ro from '../../../../../assets/i18n/ro.json';
import {
  SubscriptionApi,
  SubscriptionPlanPricesResponse,
  SubscriptionResponse,
  SubscriptionUsageResponse,
} from '../../../../core/api/subscription.api';
import { SUBSCRIPTION_PLANS } from '../../../../core/models/subscription.model';
import { User } from '../../../../core/models/user.model';
import { LanguageService } from '../../../../core/services/language.service';
import { ToastService } from '../../../../core/services/toast.service';
import { SubscriptionManagementComponent } from './subscription-management.component';

class StaticTranslocoLoader implements TranslocoLoader {
  getTranslation(lang: string) {
    return of(lang === 'ro' ? ro : en);
  }
}

const MOCK_USER: User = {
  id: 7,
  firstName: 'Elena',
  lastName: 'Ionescu',
  username: 'elena.i',
  email: 'elena@setora.ro',
  phoneNumber: '+40 722 000 111',
  role: 'ADMIN',
};

const MOCK_PLANS: SubscriptionPlanPricesResponse[] = SUBSCRIPTION_PLANS.map((plan) => ({
  id: plan.id,
  monthlyPrice: plan.monthlyPrice,
  yearlyPrice: plan.yearlyPrice,
  currency: plan.currency,
  limits: { ...plan.limits },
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
  usage: { employees: 21, activeServices: 30, monthlyBookings: 2000, businesses: 3 },
  limits: { employees: 25, activeServices: 60, monthlyBookings: 2000, businesses: 5 },
};

describe('SubscriptionManagementComponent', () => {
  let component: SubscriptionManagementComponent;
  let fixture: ComponentFixture<SubscriptionManagementComponent>;
  let toast: ToastService;
  let apiMock: {
    getPlans: ReturnType<typeof vi.fn>;
    getMySubscription: ReturnType<typeof vi.fn>;
    getTransactions: ReturnType<typeof vi.fn>;
    getUsage: ReturnType<typeof vi.fn>;
    changePlan: ReturnType<typeof vi.fn>;
    cancelSubscription: ReturnType<typeof vi.fn>;
    reactivateSubscription: ReturnType<typeof vi.fn>;
    createPortalSession: ReturnType<typeof vi.fn>;
    createCheckoutSession: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    localStorage.clear();

    apiMock = {
      getPlans: vi.fn(() => of(MOCK_PLANS)),
      getMySubscription: vi.fn(() => of(MOCK_SUBSCRIPTION)),
      getTransactions: vi.fn(() => of([])),
      getUsage: vi.fn(() => of(MOCK_USAGE)),
      changePlan: vi.fn(() => of(void 0)),
      cancelSubscription: vi.fn(() => of(void 0)),
      reactivateSubscription: vi.fn(() => of(void 0)),
      createPortalSession: vi.fn(() => of({ portalUrl: 'https://stripe.test/portal' })),
      createCheckoutSession: vi.fn(() => of({ checkoutUrl: 'https://stripe.test/checkout' })),
    };

    await TestBed.configureTestingModule({
      imports: [SubscriptionManagementComponent],
      providers: [
        provideRouter([]),
        { provide: SubscriptionApi, useValue: apiMock },
        provideTransloco({
          config: {
            availableLangs: ['en', 'ro'],
            defaultLang: 'en',
            reRenderOnLangChange: true,
          },
          loader: StaticTranslocoLoader,
        }),
      ],
    }).compileComponents();

    toast = TestBed.inject(ToastService);
    TestBed.inject(LanguageService).setLang('en');

    fixture = TestBed.createComponent(SubscriptionManagementComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('user', MOCK_USER);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  afterEach(() => {
    toast.dismiss();
  });

  it('computes and renders usage metrics from backend usage and limits', () => {
    const metrics = component.usageMetrics();

    expect(metrics.find((m) => m.key === 'employees')).toMatchObject({
      used: 21,
      limit: 25,
      status: 'warning',
    });
    expect(metrics.find((m) => m.key === 'activeServices')).toMatchObject({
      used: 30,
      limit: 60,
      status: 'normal',
    });
    expect(metrics.find((m) => m.key === 'monthlyBookings')).toMatchObject({
      used: 2000,
      limit: 2000,
      status: 'exceeded',
    });
    expect(metrics.find((m) => m.key === 'businesses')).toMatchObject({
      used: 3,
      limit: 5,
      status: 'normal',
    });

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('21');
    expect(text).toContain('2,000');
  });

  it('blocks downgrade to Basic when backend usage exceeds Basic limits', () => {
    component.openChangePlanModal();
    component.selectPlan('basic');
    fixture.detectChanges();

    expect(component.changeDirection()).toBe('downgrade');
    expect(component.downgradeViolations().map((v) => v.key)).toEqual([
      'employees',
      'activeServices',
      'monthlyBookings',
      'businesses',
    ]);
    expect(component.canConfirmPlanChange()).toBe(false);
  });

  it('shows backend error message in toast when plan change fails with HTTP error', () => {
    apiMock.changePlan.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: { message: 'Current usage exceeds the limits of the basic plan' },
          }),
      ),
    );

    component.openChangePlanModal();
    component.selectPlan('enterprise');
    component.confirmPlanChange();

    expect(toast.toasts().at(-1)?.key).toBe('Current usage exceeds the limits of the basic plan');
  });
});
