import { computed, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideTransloco, TranslocoLoader } from '@ngneat/transloco';
import { of } from 'rxjs';
import en from '../../../../../assets/i18n/en.json';
import ro from '../../../../../assets/i18n/ro.json';
import { User } from '../../../../core/models/user.model';
import { BusinessService } from '../../../../core/services/business.service';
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

describe('SubscriptionManagementComponent', () => {
  let component: SubscriptionManagementComponent;
  let fixture: ComponentFixture<SubscriptionManagementComponent>;
  let toast: ToastService;
  let language: LanguageService;
  const ownedCountSignal = signal<number | null>(1);

  const mockBusinessService = {
    ownedCount: ownedCountSignal.asReadonly(),
    hasOwnedBusinesses: computed(() => (ownedCountSignal() ?? 0) > 0),
    ensureOwnedStatus: () => of((ownedCountSignal() ?? 0) > 0),
  };

  beforeEach(async () => {
    localStorage.clear();
    ownedCountSignal.set(1);

    await TestBed.configureTestingModule({
      imports: [SubscriptionManagementComponent],
      providers: [
        provideRouter([]),
        { provide: BusinessService, useValue: mockBusinessService },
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
    language = TestBed.inject(LanguageService);
    language.setLang('en');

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

  it('renders Enterprise plan by default with billing info, registered businesses usage, and billing history', () => {
    const el = fixture.nativeElement as HTMLElement;
    const text = el.textContent ?? '';

    expect(text).toContain('Enterprise');
    expect(text).toContain('Active');
    expect(text).toContain('499 RON');
    expect(text).toContain('4242');
    expect(text).toContain('Employees');
    expect(text).toContain('Active services');
    expect(text).toContain('Monthly bookings');
    expect(text).toContain('Registered businesses');

    const rows = el.querySelectorAll('.history-table tbody tr');
    expect(rows.length).toBeGreaterThan(0);
    expect(el.querySelector('.history-table thead')?.textContent).toContain('Payment card');
    expect(rows[0].querySelector('.cell-card')?.textContent).toContain('4242');
  });

  it('hides business billing and shows Free Client plan when the user owns no businesses', () => {
    ownedCountSignal.set(0);
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    const text = el.textContent ?? '';

    expect(text).toContain('Account plan');
    expect(text).toContain('Client account');
    expect(text).toContain('Register a business');
    expect(el.querySelector('.history-table')).toBeNull();
    expect(el.querySelector('.usage-grid')).toBeNull();
  });

  it('toggles auto-renewal via the switch and shows a toast', () => {
    const el = fixture.nativeElement as HTMLElement;
    const toggle = el.querySelector<HTMLButtonElement>('button[role="switch"]');
    expect(toggle).not.toBeNull();
    expect(toggle?.getAttribute('aria-checked')).toBe('true');

    toggle?.click();
    fixture.detectChanges();

    expect(toggle?.getAttribute('aria-checked')).toBe('false');
    expect(toast.toasts().at(-1)?.key).toBe('SETTINGS.SUBSCRIPTION.TOAST.AUTORENEW_OFF');
  });

  it('cancels and resumes subscription with toast feedback', () => {
    component.confirmCancelSubscription();
    fixture.detectChanges();

    expect(component.isCancelled()).toBe(true);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Cancelled');
    expect(toast.toasts().at(-1)?.key).toBe('SETTINGS.SUBSCRIPTION.TOAST.CANCELLED');

    component.resumeSubscription();
    fixture.detectChanges();

    expect(component.isActive()).toBe(true);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Active');
    expect(toast.toasts().at(-1)?.key).toBe('SETTINGS.SUBSCRIPTION.TOAST.RESUMED');
  });

  it('allows changing the payment card and shows a confirmation toast', () => {
    component.openPaymentModal();
    component.paymentForm.setValue({
      holderName: 'Elena Ionescu',
      cardNumber: '5412 7512 3412 3456',
      expiry: '12/29',
      cvc: '321',
    });
    component.cardDigitsPreview.set('5412751234123456');
    component.savePaymentMethod();
    fixture.detectChanges();

    expect(component.paymentModalOpen()).toBe(false);
    expect(component.subscription()?.paymentMethod?.brand).toBe('Mastercard');
    expect(component.subscription()?.paymentMethod?.last4).toBe('3456');
    expect(toast.toasts().at(-1)?.key).toBe('SETTINGS.SUBSCRIPTION.TOAST.PAYMENT_UPDATED');
  });

  it('rejects whitespace-only holder name and unsupported card brand prefixes', () => {
    component.openPaymentModal();
    component.paymentForm.setValue({
      holderName: '   ',
      cardNumber: '9999 1111 2222 3333',
      expiry: '12/29',
      cvc: '321',
    });
    component.cardDigitsPreview.set('9999111122223333');
    component.savePaymentMethod();

    expect(component.paymentModalOpen()).toBe(true);
    expect(component.paymentForm.controls.holderName.invalid).toBe(true);
    expect(component.paymentForm.controls.cardNumber.hasError('unsupportedBrand')).toBe(true);
    expect(component.detectedCardBrand()).toBeNull();
    expect(component.subscription()?.paymentMethod?.last4).toBe('4242');
  });

  it('blocks downgrade to Basic or Free when usage exceeds limits and allows valid downgrade to Pro', () => {
    component.openChangePlanModal();
    component.selectPlan('basic');
    fixture.detectChanges();

    expect(component.changeDirection()).toBe('downgrade');
    expect(component.downgradeViolations().length).toBeGreaterThan(0);
    expect(component.canConfirmPlanChange()).toBe(false);

    // Attempting to confirm a blocked downgrade does not switch plans
    component.confirmPlanChange();
    fixture.detectChanges();
    expect(component.subscription()?.planId).toBe('enterprise');
    expect(component.changePlanModalOpen()).toBe(true);
    expect(toast.toasts().at(-1)?.key).toBe('SETTINGS.SUBSCRIPTION.TOAST.DOWNGRADE_BLOCKED');

    // Selecting Pro (which accommodates current usage) succeeds
    component.selectPlan('pro');
    fixture.detectChanges();
    expect(component.downgradeViolations().length).toBe(0);
    expect(component.canConfirmPlanChange()).toBe(true);

    component.confirmPlanChange();
    fixture.detectChanges();
    expect(component.subscription()?.planId).toBe('pro');
    expect(component.changePlanModalOpen()).toBe(false);
    expect(toast.toasts().at(-1)?.key).toBe('SETTINGS.SUBSCRIPTION.TOAST.DOWNGRADED');
  });

  it('blocks downgrade to Pro if the user owns more businesses than Pro allows', () => {
    ownedCountSignal.set(6);
    component.openChangePlanModal();
    component.selectPlan('pro');
    fixture.detectChanges();

    expect(component.downgradeViolations().some((v) => v.key === 'businesses')).toBe(true);
    expect(component.canConfirmPlanChange()).toBe(false);
  });

  it('translates all subscription content when switching language to Romanian', async () => {
    language.setLang('ro');
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    const text = (fixture.nativeElement as HTMLElement).textContent ?? '';
    expect(text).toContain('Abonament și facturare');
    expect(text).toContain('Enterprise');
    expect(text).toContain('Activ');
    expect(text).toContain('Reînnoire automată');
    expect(text).toContain('Schimbă cardul');
    expect(text).toContain('Angajați');
    expect(text).toContain('Servicii active');
    expect(text).toContain('Programări lunare');
    expect(text).toContain('Afaceri înregistrate');
    expect(text).toContain('Istoric facturare');
  });
});
