import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslocoDirective } from '@ngneat/transloco';
import { AuthService } from '../../core/services/auth.service';
import { AuthPromptService } from '../../core/services/auth-prompt.service';
import { LanguageService } from '../../core/services/language.service';
import {
  BillingCycle,
  SUBSCRIPTION_PLANS,
  SubscriptionPlan,
  getPlanPrice,
} from '../../core/models/subscription.model';
import {
  LucideArrowRight,
  LucideCheck,
  LucideHeart,
  LucideMapPin,
  LucideMinus,
  LucidePlus,
  LucideStar,
  LucideX,
} from '@lucide/angular';

@Component({
  selector: 'app-landing',
  standalone: true,
  imports: [
    RouterLink,
    TranslocoDirective,
    LucideArrowRight,
    LucideCheck,
    LucideHeart,
    LucideMapPin,
    LucidePlus,
    LucideMinus,
    LucideStar,
    LucideX,
  ],
  templateUrl: './landing.component.html',
  styleUrl: './landing.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LandingComponent {
  readonly auth = inject(AuthService);
  private readonly authPrompt = inject(AuthPromptService);
  private readonly language = inject(LanguageService);

  readonly plans = SUBSCRIPTION_PLANS;
  readonly billingCycle = signal<BillingCycle>('monthly');
  readonly openFaq = signal<number | null>(0);
  readonly legalModal = signal<'terms' | 'privacy' | null>(null);

  private readonly locale = computed(() =>
    this.language.currentLang() === 'ro' ? 'ro-RO' : 'en-US',
  );

  readonly faqKeys = [
    { q: 'LANDING.FAQ.Q1', a: 'LANDING.FAQ.A1' },
    { q: 'LANDING.FAQ.Q2', a: 'LANDING.FAQ.A2' },
    { q: 'LANDING.FAQ.Q3', a: 'LANDING.FAQ.A3' },
  ] as const;

  readonly days = [
    { labelKey: 'LANDING.FEATURES.DAY_MON', num: '07', active: false },
    { labelKey: 'LANDING.FEATURES.DAY_TUE', num: '08', active: false },
    { labelKey: 'LANDING.FEATURES.DAY_WED', num: '09', active: true },
    { labelKey: 'LANDING.FEATURES.DAY_THU', num: '10', active: false },
    { labelKey: 'LANDING.FEATURES.DAY_FRI', num: '11', active: false },
  ] as const;

  openCreateBusinessPrompt(): void {
    this.authPrompt.require('AUTH_PROMPT.REASON.CREATE_BUSINESS', '/register-business');
  }

  setBillingCycle(cycle: BillingCycle): void {
    this.billingCycle.set(cycle);
  }

  planPrice(plan: SubscriptionPlan): number {
    return getPlanPrice(plan, this.billingCycle());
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

  toggleFaq(index: number): void {
    this.openFaq.update((current) => (current === index ? null : index));
  }
}
