import { TestBed } from '@angular/core/testing';
import { SubscriptionService } from './subscription.service';
import { User } from '../models/user.model';

const TEST_USER: User = {
  id: 42,
  firstName: 'Alex',
  lastName: 'Popescu',
  username: 'alex.popescu',
  email: 'alex@example.com',
  phoneNumber: '+40 712 345 678',
  role: 'ADMIN',
};

describe('SubscriptionService', () => {
  let service: SubscriptionService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({});
    service = TestBed.inject(SubscriptionService);
    service.loadForUser(TEST_USER);
  });

  it('loads an active Enterprise monthly subscription by default with billing history', () => {
    const sub = service.subscription();
    expect(sub).not.toBeNull();
    expect(sub?.planId).toBe('enterprise');
    expect(sub?.status).toBe('ACTIVE');
    expect(sub?.billingCycle).toBe('monthly');
    expect(sub?.autoRenew).toBe(true);
    expect(sub?.nextBillingDate).toBe(sub?.currentPeriodEnd);
    expect(sub?.paymentMethod?.last4).toBe('4242');
    expect(service.currentPrice()).toBe(499);
    expect(sub?.transactions.length).toBeGreaterThan(0);
    expect(sub?.transactions[0].planId).toBe('enterprise');
  });

  it('allows downgrading to Pro yearly, records DOWNGRADE kind and a yearly billing period', () => {
    const initialCount = service.subscription()!.transactions.length;

    const changed = service.changePlan('pro', 'yearly');

    expect(changed).toBe(true);
    const sub = service.subscription()!;
    expect(sub.planId).toBe('pro');
    expect(sub.billingCycle).toBe('yearly');
    expect(sub.status).toBe('ACTIVE');
    expect(service.currentPrice()).toBe(2490);
    expect(sub.transactions.length).toBe(initialCount + 1);
    expect(sub.transactions[0].planId).toBe('pro');
    expect(sub.transactions[0].kind).toBe('DOWNGRADE');
    expect(sub.transactions[0].amount).toBe(2490);

    const startYear = Number(sub.currentPeriodStart.slice(0, 4));
    const endYear = Number(sub.currentPeriodEnd.slice(0, 4));
    expect(endYear - startYear).toBe(1);
  });

  it('blocks downgrading to Basic or Free when current usage exceeds plan limits', () => {
    const initialCount = service.subscription()!.transactions.length;

    expect(service.changePlan('basic', 'monthly')).toBe(false);
    expect(service.changePlan('free', 'monthly')).toBe(false);

    const sub = service.subscription()!;
    expect(sub.planId).toBe('enterprise');
    expect(sub.transactions.length).toBe(initialCount);
  });

  it('cancels and resumes a paid subscription cleanly', () => {
    service.cancelSubscription();
    let sub = service.subscription()!;
    expect(sub.status).toBe('CANCELLED');
    expect(sub.autoRenew).toBe(false);
    expect(sub.nextBillingDate).toBeNull();

    service.resumeSubscription();
    sub = service.subscription()!;
    expect(sub.status).toBe('ACTIVE');
    expect(sub.autoRenew).toBe(true);
    expect(sub.nextBillingDate).toBe(sub.currentPeriodEnd);
  });

  it('toggles auto-renewal on and off and updates next billing date', () => {
    service.setAutoRenew(false);
    expect(service.subscription()!.autoRenew).toBe(false);
    expect(service.subscription()!.nextBillingDate).toBeNull();

    service.setAutoRenew(true);
    expect(service.subscription()!.autoRenew).toBe(true);
    expect(service.subscription()!.nextBillingDate).toBe(service.subscription()!.currentPeriodEnd);
  });

  it('allows downgrading to Free when usage is within Free limits and prevents cancelling Free', () => {
    const initialCount = service.subscription()!.transactions.length;

    const changed = service.changePlan('free', 'monthly', {
      employees: 1,
      activeServices: 3,
      monthlyBookings: 20,
      businesses: 1,
    });
    expect(changed).toBe(true);

    service.cancelSubscription();

    const sub = service.subscription()!;
    expect(sub.planId).toBe('free');
    expect(sub.status).toBe('ACTIVE');
    expect(sub.autoRenew).toBe(false);
    expect(sub.nextBillingDate).toBeNull();
    expect(service.currentPrice()).toBe(0);
    expect(sub.transactions.length).toBe(initialCount);
  });

  it('updates payment method and records the new card on subsequent transactions', () => {
    service.updatePaymentMethod({
      brand: 'Mastercard',
      last4: '8888',
      expiryMonth: 11,
      expiryYear: 2029,
      holderName: 'Alex Popescu',
    });

    const pm = service.subscription()!.paymentMethod;
    expect(pm).toEqual({
      brand: 'Mastercard',
      last4: '8888',
      expiryMonth: 11,
      expiryYear: 2029,
      holderName: 'Alex Popescu',
    });

    service.changePlan('pro', 'monthly');
    expect(service.subscription()!.transactions[0].paymentBrand).toBe('Mastercard');
    expect(service.subscription()!.transactions[0].paymentLast4).toBe('8888');
  });

  it('clears in-memory subscription state on reset', () => {
    expect(service.subscription()).not.toBeNull();
    service.reset();
    expect(service.subscription()).toBeNull();
  });
});
