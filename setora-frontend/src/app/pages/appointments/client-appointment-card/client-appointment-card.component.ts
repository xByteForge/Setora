import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslocoModule } from '@ngneat/transloco';
import {
  LucideArrowUpRight,
  LucideBan,
  LucideBanknote,
  LucideCalendar,
  LucideCircleCheck,
  LucideClock,
  LucideCreditCard,
  LucideMapPin,
  LucidePencil,
  LucidePhone,
  LucideStar,
  LucideStickyNote,
  LucideUser,
} from '@lucide/angular';
import {
  ClientAppointment,
  ClientAppointmentState,
} from '../../../core/services/client-appointments.service';
import { LanguageService } from '../../../core/services/language.service';
import { BUSINESS_TIMEZONE, businessDate } from '../../../core/utils/date.util';

const CURRENCY = 'RON';

function parseIsoDayNumber(dateStr: string): number {
  const [y, m, d] = dateStr.split('-').map(Number);
  return Math.floor(Date.UTC(y, m - 1, d) / 86_400_000);
}

@Component({
  selector: 'app-client-appointment-card',
  standalone: true,
  imports: [
    RouterLink,
    TranslocoModule,
    LucideArrowUpRight,
    LucideBan,
    LucideBanknote,
    LucideCalendar,
    LucideCircleCheck,
    LucideClock,
    LucideCreditCard,
    LucideMapPin,
    LucidePencil,
    LucidePhone,
    LucideStar,
    LucideStickyNote,
    LucideUser,
  ],
  templateUrl: './client-appointment-card.component.html',
  styleUrl: './client-appointment-card.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClientAppointmentCardComponent {
  private readonly language = inject(LanguageService);

  readonly appointment = input.required<ClientAppointment>();
  readonly nowMs = input<number>(Date.now());
  readonly busy = input(false);

  readonly cancelRequested = output<ClientAppointment>();
  readonly editNoteRequested = output<ClientAppointment>();
  readonly reviewRequested = output<ClientAppointment>();

  readonly imageFailed = signal(false);
  readonly thumbnailUrl = computed(() => this.appointment().business?.thumbnailUrl ?? null);

  constructor() {
    effect(() => {
      this.thumbnailUrl();
      this.imageFailed.set(false);
    });
  }

  readonly locale = computed(() => (this.language.currentLang() === 'ro' ? 'ro-RO' : 'en-US'));

  readonly businessRoute = computed<(string | number)[]>(() => {
    const a = this.appointment();
    return a.business?.slug
      ? ['/business', a.businessId, a.business.slug]
      : ['/business', a.businessId];
  });

  readonly businessInitials = computed(() => {
    const name = this.appointment().business?.name?.trim();
    if (!name) return 'S';
    return name
      .split(/\s+/)
      .slice(0, 2)
      .map((part) => part.charAt(0).toUpperCase())
      .join('');
  });

  readonly formattedDate = computed(() => {
    const dateStr = this.appointment().date;
    const [y, m, d] = dateStr.split('-').map(Number);
    if (!y || !m || !d) return dateStr;
    const utcDate = new Date(Date.UTC(y, m - 1, d, 12, 0, 0));
    return new Intl.DateTimeFormat(this.locale(), {
      weekday: 'short',
      day: 'numeric',
      month: 'short',
      year: 'numeric',
      timeZone: 'UTC',
    }).format(utcDate);
  });

  readonly dateBadgeDay = computed(() => {
    const parts = this.appointment().date.split('-');
    return parts[2] ? String(Number(parts[2])) : '';
  });

  readonly dateBadgeMonth = computed(() => {
    const [y, m, d] = this.appointment().date.split('-').map(Number);
    if (!y || !m || !d) return '';
    const utcDate = new Date(Date.UTC(y, m - 1, d, 12, 0, 0));
    return new Intl.DateTimeFormat(this.locale(), {
      month: 'short',
      timeZone: 'UTC',
    })
      .format(utcDate)
      .replace('.', '')
      .toUpperCase();
  });

  readonly relativeTag = computed<{ key: string; params?: Record<string, number> } | null>(() => {
    const a = this.appointment();
    if (a.state !== 'upcoming') return null;

    const tz = a.business?.timezone || BUSINESS_TIMEZONE;
    const today = businessDate(new Date(this.nowMs()).toISOString(), tz);
    const diffDays = parseIsoDayNumber(a.date) - parseIsoDayNumber(today);

    if (diffDays === 0) return { key: 'CLIENT_APPOINTMENTS.RELATIVE.TODAY' };
    if (diffDays === 1) return { key: 'CLIENT_APPOINTMENTS.RELATIVE.TOMORROW' };
    if (diffDays > 1 && diffDays <= 7) {
      return { key: 'CLIENT_APPOINTMENTS.RELATIVE.IN_DAYS', params: { count: diffDays } };
    }
    return null;
  });

  readonly statusLabelKey = computed(() => {
    const map: Record<ClientAppointmentState, string> = {
      upcoming: 'CLIENT_APPOINTMENTS.STATUS.UPCOMING',
      in_progress: 'CLIENT_APPOINTMENTS.STATUS.IN_PROGRESS',
      completed: 'CLIENT_APPOINTMENTS.STATUS.COMPLETED',
      cancelled: 'CLIENT_APPOINTMENTS.STATUS.CANCELLED',
      unavailable: 'CLIENT_APPOINTMENTS.STATUS.UNAVAILABLE',
    };
    return map[this.appointment().state];
  });

  readonly locationLabel = computed(() => {
    const biz = this.appointment().business;
    if (!biz) return null;
    const parts = [biz.address, biz.locationName].filter((p): p is string => !!p?.trim());
    return parts.length > 0 ? parts.join(' · ') : null;
  });

  readonly formattedPrice = computed(() => {
    const price = this.appointment().price;
    const formatted = new Intl.NumberFormat(this.locale(), {
      maximumFractionDigits: 2,
    }).format(price);
    return `${formatted} ${CURRENCY}`;
  });

  readonly paymentMethodKey = computed(() => {
    const method = this.appointment().paymentMethod;
    if (!method) return null;
    return `APPOINTMENTS.DETAILS.PAYMENT.METHOD.${method}`;
  });

  readonly isOnlinePayment = computed(() => this.appointment().paymentMethod === 'ONLINE');

  onImageError(): void {
    this.imageFailed.set(true);
  }
}
