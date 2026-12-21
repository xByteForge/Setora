import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslocoDirective } from '@ngneat/transloco';
import { AuthService } from '../../core/services/auth.service';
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
  readonly openFaq = signal<number | null>(0);
  readonly legalModal = signal<'terms' | 'privacy' | null>(null);

  readonly faqKeys = [
    { q: 'LANDING.FAQ.Q1', a: 'LANDING.FAQ.A1' },
    { q: 'LANDING.FAQ.Q2', a: 'LANDING.FAQ.A2' },
    { q: 'LANDING.FAQ.Q3', a: 'LANDING.FAQ.A3' },
  ] as const;

  readonly days = [
    { label: 'Lu', num: '07', active: false },
    { label: 'Ma', num: '08', active: false },
    { label: 'Mi', num: '09', active: true },
    { label: 'Jo', num: '10', active: false },
    { label: 'Vi', num: '11', active: false },
  ] as const;

  toggleFaq(index: number): void {
    this.openFaq.update((current) => (current === index ? null : index));
  }
}
