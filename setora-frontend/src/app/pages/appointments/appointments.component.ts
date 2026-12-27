import { isPlatformBrowser } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  effect,
  inject,
  PLATFORM_ID,
  signal,
  untracked,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Params, Router, RouterLink } from '@angular/router';
import { TranslocoModule, TranslocoService } from '@ngneat/transloco';
import {
  LucideCalendar,
  LucideCalendarCheck,
  LucideCalendarClock,
  LucideCalendarOff,
  LucideCalendarX,
  LucideCompass,
  LucideRefreshCw,
  LucideRotateCcw,
  LucideSearch,
  LucideStar,
  LucideX,
} from '@lucide/angular';
import { ApiError } from '../../core/api/api-error.interceptor';
import { ModalComponent } from '../../core/layout/modal/modal.component';
import { PaginationComponent } from '../../core/layout/pagination/pagination.component';
import { UniversalSearchComponent } from '../../core/layout/universal-search/universal-search.component';
import { AuthService } from '../../core/services/auth.service';
import {
  ClientAppointment,
  ClientAppointmentsService,
  LookbackPeriod,
  recomputeAppointmentTiming,
} from '../../core/services/client-appointments.service';
import { LanguageService } from '../../core/services/language.service';
import { NotificationService } from '../../core/services/notifcations.service';
import { ToastService } from '../../core/services/toast.service';
import { UserService } from '../../core/services/user.service';
import { ClientAppointmentCardComponent } from './client-appointment-card/client-appointment-card.component';

export type AppointmentFilterTab = 'all' | 'upcoming' | 'past' | 'cancelled';
export type AppointmentSortOption = 'smart' | 'dateDesc' | 'dateAsc' | 'priceDesc' | 'priceAsc';

const DEFAULT_LOOKBACK: LookbackPeriod = '90d';
const DEFAULT_SORT: AppointmentSortOption = 'smart';
const DEFAULT_PAGE_SIZE = 6;
const VALID_TABS: readonly AppointmentFilterTab[] = ['all', 'upcoming', 'past', 'cancelled'];
const VALID_LOOKBACKS: readonly LookbackPeriod[] = ['30d', '90d', '180d', '365d', 'all'];
const VALID_SORTS: readonly AppointmentSortOption[] = [
  'smart',
  'dateDesc',
  'dateAsc',
  'priceDesc',
  'priceAsc',
];
const VALID_PAGE_SIZES = [6, 12, 24] as const;
const MAX_NOTE_LENGTH = 1000;
const MAX_REVIEW_LENGTH = 1000;
const LIVE_CLOCK_INTERVAL_MS = 60_000;

function normalizeText(value: string | null | undefined): string {
  return (value ?? '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim();
}

function parsePositiveInt(raw: string | null, fallback: number): number {
  if (!raw) return fallback;
  const parsed = Number(raw);
  return Number.isInteger(parsed) && parsed >= 1 ? parsed : fallback;
}

@Component({
  selector: 'app-appointments',
  standalone: true,
  imports: [
    RouterLink,
    TranslocoModule,
    LucideCalendar,
    LucideCalendarCheck,
    LucideCalendarClock,
    LucideCalendarOff,
    LucideCalendarX,
    LucideCompass,
    LucideRefreshCw,
    LucideRotateCcw,
    LucideSearch,
    LucideStar,
    LucideX,
    ClientAppointmentCardComponent,
    PaginationComponent,
    ModalComponent,
    UniversalSearchComponent,
  ],
  templateUrl: './appointments.component.html',
  styleUrl: './appointments.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AppointmentsComponent {
  private readonly auth = inject(AuthService);
  private readonly userService = inject(UserService);
  private readonly clientAppointments = inject(ClientAppointmentsService);
  private readonly notifications = inject(NotificationService);
  private readonly toast = inject(ToastService);
  private readonly transloco = inject(TranslocoService);
  private readonly language = inject(LanguageService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly isBrowser = isPlatformBrowser(inject(PLATFORM_ID));

  readonly skeletonSlots = [1, 2, 3, 4, 5, 6];
  readonly starSlots = [1, 2, 3, 4, 5];
  readonly maxNoteLength = MAX_NOTE_LENGTH;
  readonly maxReviewLength = MAX_REVIEW_LENGTH;

  readonly lookbackOptions: readonly { value: LookbackPeriod; labelKey: string }[] = [
    { value: '30d', labelKey: 'CLIENT_APPOINTMENTS.LOOKBACK.LAST_30_DAYS' },
    { value: '90d', labelKey: 'CLIENT_APPOINTMENTS.LOOKBACK.LAST_3_MONTHS' },
    { value: '180d', labelKey: 'CLIENT_APPOINTMENTS.LOOKBACK.LAST_6_MONTHS' },
    { value: '365d', labelKey: 'CLIENT_APPOINTMENTS.LOOKBACK.LAST_12_MONTHS' },
    { value: 'all', labelKey: 'CLIENT_APPOINTMENTS.LOOKBACK.ALL_TIME' },
  ];

  readonly sortOptions: readonly { value: AppointmentSortOption; labelKey: string }[] = [
    { value: 'smart', labelKey: 'CLIENT_APPOINTMENTS.SORT.SMART' },
    { value: 'dateDesc', labelKey: 'CLIENT_APPOINTMENTS.SORT.DATE_DESC' },
    { value: 'dateAsc', labelKey: 'CLIENT_APPOINTMENTS.SORT.DATE_ASC' },
    { value: 'priceDesc', labelKey: 'CLIENT_APPOINTMENTS.SORT.PRICE_DESC' },
    { value: 'priceAsc', labelKey: 'CLIENT_APPOINTMENTS.SORT.PRICE_ASC' },
  ];

  private readonly rawAppointments = signal<ClientAppointment[]>([]);
  readonly nowMs = signal(Date.now());
  readonly appointments = computed<ClientAppointment[]>(() => {
    const now = this.nowMs();
    return this.rawAppointments().map((item) => recomputeAppointmentTiming(item, now));
  });

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  readonly activeTab = signal<AppointmentFilterTab>(this.readInitialTab());
  readonly searchQuery = signal<string>(this.route.snapshot.queryParamMap.get('q') ?? '');
  readonly lookback = signal<LookbackPeriod>(this.readInitialLookback());
  readonly sortBy = signal<AppointmentSortOption>(this.readInitialSort());

  readonly page = signal(parsePositiveInt(this.route.snapshot.queryParamMap.get('page'), 1));
  readonly pageSize = signal(this.readInitialPageSize());

  private readonly refreshTrigger = signal(0);
  private readonly userId = computed(() => this.userService.currentUser()?.id ?? null);

  readonly upcomingCount = computed(
    () =>
      this.appointments().filter((a) => a.state === 'upcoming' || a.state === 'in_progress').length,
  );
  readonly completedCount = computed(
    () => this.appointments().filter((a) => a.state === 'completed').length,
  );
  readonly cancelledCount = computed(
    () => this.appointments().filter((a) => a.state === 'cancelled').length,
  );
  readonly totalCount = computed(() => this.appointments().length);

  readonly hasActiveFilters = computed(
    () =>
      this.activeTab() !== 'all' ||
      this.searchQuery().length > 0 ||
      this.sortBy() !== DEFAULT_SORT ||
      this.lookback() !== DEFAULT_LOOKBACK,
  );

  readonly filteredAppointments = computed<ClientAppointment[]>(() => {
    const tab = this.activeTab();
    const query = normalizeText(this.searchQuery());
    const sort = this.sortBy();

    const filtered = this.appointments().filter((item) => {
      if (tab === 'upcoming' && item.state !== 'upcoming' && item.state !== 'in_progress') {
        return false;
      }
      if (tab === 'past' && item.state !== 'completed') {
        return false;
      }
      if (tab === 'cancelled' && item.state !== 'cancelled') {
        return false;
      }

      if (!query) return true;

      const searchable = [
        item.serviceName,
        item.employeeName,
        item.business?.name,
        item.business?.categoryName,
        item.business?.address,
        item.business?.locationName,
        item.clientNote,
      ];
      return searchable.some((field) => normalizeText(field).includes(query));
    });

    return [...filtered].sort((a, b) => this.compareAppointments(a, b, sort));
  });

  readonly safePage = computed(() => {
    const total = this.filteredAppointments().length;
    const totalPages = Math.max(1, Math.ceil(total / this.pageSize()));
    return Math.min(this.page(), totalPages);
  });

  readonly pagedAppointments = computed(() => {
    const start = (this.safePage() - 1) * this.pageSize();
    return this.filteredAppointments().slice(start, start + this.pageSize());
  });

  // Cancel modal state
  readonly cancellingTarget = signal<ClientAppointment | null>(null);
  readonly cancelBusy = signal(false);
  readonly cancelError = signal<string | null>(null);

  // Edit note modal state
  readonly noteTarget = signal<ClientAppointment | null>(null);
  readonly noteDraft = signal('');
  readonly noteBusy = signal(false);
  readonly noteError = signal<string | null>(null);
  readonly noteUnchanged = computed(() => {
    const target = this.noteTarget();
    if (!target) return true;
    return this.noteDraft().trim() === (target.clientNote ?? '');
  });

  // Review modal state
  readonly reviewTarget = signal<ClientAppointment | null>(null);
  readonly reviewRating = signal(0);
  readonly reviewHover = signal(0);
  readonly reviewComment = signal('');
  readonly reviewBusy = signal(false);
  readonly reviewError = signal<string | null>(null);

  readonly anyMutationBusy = computed(
    () => this.cancelBusy() || this.noteBusy() || this.reviewBusy(),
  );

  private silentReload = false;

  constructor() {
    if (this.isBrowser) {
      const clockId = setInterval(() => this.nowMs.set(Date.now()), LIVE_CLOCK_INTERVAL_MS);
      this.destroyRef.onDestroy(() => clearInterval(clockId));
    }

    this.notifications.received$.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((notif) => {
      if (
        notif.kind === 'BOOKING_CANCELLED' ||
        notif.kind === 'BOOKING_CONFIRMED' ||
        notif.kind === 'BOOKING_UPDATED'
      ) {
        this.silentReload = true;
        this.refreshTrigger.update((v) => v + 1);
      }
    });

    effect((onCleanup) => {
      const uid = this.userId();
      const period = this.lookback();
      this.refreshTrigger();
      const isSilent = this.silentReload;
      this.silentReload = false;

      if (uid === null) {
        // Keep skeleton loading during SSR or while authenticated user profile is still resolving.
        if (!this.isBrowser || this.auth.isAuthenticated()) {
          this.loading.set(true);
        } else {
          this.loading.set(false);
          this.rawAppointments.set([]);
        }
        return;
      }

      if (!isSilent) {
        this.loading.set(true);
      }
      this.error.set(null);

      const sub = this.clientAppointments.loadForClient(uid, period).subscribe({
        next: (items) => {
          this.nowMs.set(Date.now());
          this.rawAppointments.set(items);
          this.loading.set(false);
        },
        error: (err: unknown) => {
          if (!isSilent) {
            this.rawAppointments.set([]);
            this.error.set(this.errorMessage(err, 'CLIENT_APPOINTMENTS.ERRORS.LOAD_FAILED'));
          }
          this.loading.set(false);
        },
      });

      onCleanup(() => sub.unsubscribe());
    });

    effect(() => {
      if (this.loading()) return;
      const clamped = this.safePage();
      untracked(() => {
        if (this.page() !== clamped) {
          this.page.set(clamped);
        }
      });
    });

    effect(() => {
      const queryParams: Params = {
        tab: this.activeTab() === 'all' ? null : this.activeTab(),
        q: this.searchQuery().trim() ? this.searchQuery() : null,
        period: this.lookback() === DEFAULT_LOOKBACK ? null : this.lookback(),
        sort: this.sortBy() === DEFAULT_SORT ? null : this.sortBy(),
        page: this.page() === 1 ? null : this.page(),
        size: this.pageSize() === DEFAULT_PAGE_SIZE ? null : this.pageSize(),
      };

      untracked(() => {
        void this.router.navigate([], {
          relativeTo: this.route,
          queryParams,
          queryParamsHandling: 'merge',
          replaceUrl: true,
        });
      });
    });
  }

  refresh(): void {
    this.clientAppointments.clearBusinessCache();
    this.refreshTrigger.update((v) => v + 1);
  }

  setTab(tab: AppointmentFilterTab): void {
    this.activeTab.set(tab);
    this.page.set(1);
  }

  onSearchInput(event: Event): void {
    this.searchQuery.set((event.target as HTMLInputElement).value);
    this.page.set(1);
  }

  clearSearch(): void {
    this.searchQuery.set('');
    this.page.set(1);
  }

  onLookbackChange(event: Event): void {
    const val = (event.target as HTMLSelectElement).value as LookbackPeriod;
    this.lookback.set(val);
    this.page.set(1);
  }

  showAllHistory(): void {
    this.lookback.set('all');
    this.page.set(1);
  }

  onSortChange(event: Event): void {
    const val = (event.target as HTMLSelectElement).value as AppointmentSortOption;
    this.sortBy.set(val);
    this.page.set(1);
  }

  resetFilters(): void {
    this.activeTab.set('all');
    this.searchQuery.set('');
    this.sortBy.set(DEFAULT_SORT);
    this.lookback.set(DEFAULT_LOOKBACK);
    this.page.set(1);
  }

  setPage(nextPage: number): void {
    this.page.set(nextPage);
    if (this.isBrowser) {
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  }

  setPageSize(size: number): void {
    this.pageSize.set(size);
    this.page.set(1);
  }

  formatModalDate(dateStr: string): string {
    const [y, m, d] = dateStr.split('-').map(Number);
    if (!y || !m || !d) return dateStr;
    const locale = this.language.currentLang() === 'ro' ? 'ro-RO' : 'en-US';
    return new Intl.DateTimeFormat(locale, {
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      year: 'numeric',
      timeZone: 'UTC',
    }).format(new Date(Date.UTC(y, m - 1, d, 12, 0, 0)));
  }

  // Cancel appointment flow
  openCancelModal(appointment: ClientAppointment): void {
    this.cancelError.set(null);
    this.cancellingTarget.set(appointment);
  }

  closeCancelModal(): void {
    if (this.cancelBusy()) return;
    this.cancellingTarget.set(null);
    this.cancelError.set(null);
  }

  confirmCancel(): void {
    const target = this.cancellingTarget();
    if (!target || this.cancelBusy()) return;

    this.cancelBusy.set(true);
    this.cancelError.set(null);

    this.clientAppointments
      .cancelAppointment(target.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.rawAppointments.update((list) =>
            list.map((item) =>
              item.id === target.id
                ? {
                    ...item,
                    status: 'CANCELLED',
                    state: 'cancelled',
                    canCancel: false,
                    canEditNote: false,
                    canReview: false,
                  }
                : item,
            ),
          );
          this.cancelBusy.set(false);
          this.cancellingTarget.set(null);
          this.toast.show('CLIENT_APPOINTMENTS.CANCEL_MODAL.SUCCESS');
        },
        error: (err: unknown) => {
          this.cancelBusy.set(false);
          this.cancelError.set(this.errorMessage(err, 'CLIENT_APPOINTMENTS.CANCEL_MODAL.ERROR'));
          this.resyncIfStaleError(err, target.id);
        },
      });
  }

  // Edit note flow
  openNoteModal(appointment: ClientAppointment): void {
    this.noteError.set(null);
    this.noteDraft.set(appointment.clientNote ?? '');
    this.noteTarget.set(appointment);
  }

  closeNoteModal(): void {
    if (this.noteBusy()) return;
    this.noteTarget.set(null);
    this.noteError.set(null);
  }

  onNoteInput(event: Event): void {
    this.noteDraft.set((event.target as HTMLTextAreaElement).value);
    this.noteError.set(null);
  }

  saveNote(): void {
    const target = this.noteTarget();
    if (!target || this.noteBusy()) return;

    const trimmed = this.noteDraft().trim();
    if (trimmed === (target.clientNote ?? '')) {
      this.noteTarget.set(null);
      return;
    }

    if (trimmed.length > MAX_NOTE_LENGTH) {
      this.noteError.set(
        this.transloco.translate('CLIENT_APPOINTMENTS.NOTE_MODAL.TOO_LONG', {
          max: MAX_NOTE_LENGTH,
        }),
      );
      return;
    }

    this.noteBusy.set(true);
    this.noteError.set(null);

    this.clientAppointments
      .updateClientNote(target.id, trimmed)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (updated) => {
          const nextNote = updated.clientNote?.trim() ? updated.clientNote.trim() : null;
          this.rawAppointments.update((list) =>
            list.map((item) => (item.id === target.id ? { ...item, clientNote: nextNote } : item)),
          );
          this.noteBusy.set(false);
          this.noteTarget.set(null);
          this.toast.show('CLIENT_APPOINTMENTS.NOTE_MODAL.SUCCESS');
        },
        error: (err: unknown) => {
          this.noteBusy.set(false);
          this.noteError.set(this.errorMessage(err, 'CLIENT_APPOINTMENTS.NOTE_MODAL.ERROR'));
          this.resyncIfStaleError(err, target.id);
        },
      });
  }

  // Leave review flow
  openReviewModal(appointment: ClientAppointment): void {
    this.reviewError.set(null);
    this.reviewRating.set(0);
    this.reviewHover.set(0);
    this.reviewComment.set('');
    this.reviewTarget.set(appointment);
  }

  closeReviewModal(): void {
    if (this.reviewBusy()) return;
    this.reviewTarget.set(null);
    this.reviewError.set(null);
  }

  setReviewRating(star: number): void {
    this.reviewRating.set(star);
    this.reviewError.set(null);
  }

  onStarKeydown(event: KeyboardEvent, currentStar: number): void {
    let nextStar: number | null = null;
    if (event.key === 'ArrowRight' || event.key === 'ArrowUp') {
      nextStar = Math.min(5, currentStar + 1);
    } else if (event.key === 'ArrowLeft' || event.key === 'ArrowDown') {
      nextStar = Math.max(1, currentStar - 1);
    } else if (event.key === 'Home') {
      nextStar = 1;
    } else if (event.key === 'End') {
      nextStar = 5;
    }
    if (nextStar === null) return;

    event.preventDefault();
    this.setReviewRating(nextStar);
    this.reviewHover.set(nextStar);

    const group = (event.currentTarget as HTMLElement | null)?.parentElement;
    const buttons = group?.querySelectorAll<HTMLButtonElement>('button[role="radio"]');
    buttons?.[nextStar - 1]?.focus();
  }

  onReviewCommentInput(event: Event): void {
    this.reviewComment.set((event.target as HTMLTextAreaElement).value);
    this.reviewError.set(null);
  }

  submitReview(): void {
    const target = this.reviewTarget();
    if (!target || this.reviewBusy()) return;

    const rating = this.reviewRating();
    if (rating < 1 || rating > 5) {
      this.reviewError.set(
        this.transloco.translate('CLIENT_APPOINTMENTS.REVIEW_MODAL.RATING_REQUIRED'),
      );
      return;
    }

    const trimmedComment = this.reviewComment().trim();
    if (trimmedComment.length > MAX_REVIEW_LENGTH) {
      this.reviewError.set(
        this.transloco.translate('CLIENT_APPOINTMENTS.REVIEW_MODAL.TOO_LONG', {
          max: MAX_REVIEW_LENGTH,
        }),
      );
      return;
    }

    this.reviewBusy.set(true);
    this.reviewError.set(null);

    this.clientAppointments
      .submitReview(target.businessId, target.id, rating, trimmedComment)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.rawAppointments.update((list) =>
            list.map((item) =>
              item.id === target.id ? { ...item, canReview: false, reviewed: true } : item,
            ),
          );
          this.reviewBusy.set(false);
          this.reviewTarget.set(null);
          this.toast.show('CLIENT_APPOINTMENTS.REVIEW_MODAL.SUCCESS');
        },
        error: (err: unknown) => {
          this.reviewBusy.set(false);
          this.reviewError.set(this.errorMessage(err, 'CLIENT_APPOINTMENTS.REVIEW_MODAL.ERROR'));
        },
      });
  }

  private resyncIfStaleError(err: unknown, appointmentId: number): void {
    if (!(err instanceof ApiError)) return;
    if (err.status !== 400 && err.status !== 404 && err.status !== 409) return;

    this.clientAppointments
      .refreshAppointmentById(appointmentId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((fresh) => {
        if (!fresh) {
          this.silentReload = true;
          this.refreshTrigger.update((v) => v + 1);
          return;
        }
        this.rawAppointments.update((list) =>
          list.map((item) => (item.id === appointmentId ? fresh : item)),
        );
      });
  }

  private readInitialTab(): AppointmentFilterTab {
    const raw = this.route.snapshot.queryParamMap.get('tab');
    return raw && (VALID_TABS as readonly string[]).includes(raw)
      ? (raw as AppointmentFilterTab)
      : 'all';
  }

  private readInitialLookback(): LookbackPeriod {
    const raw = this.route.snapshot.queryParamMap.get('period');
    return raw && (VALID_LOOKBACKS as readonly string[]).includes(raw)
      ? (raw as LookbackPeriod)
      : DEFAULT_LOOKBACK;
  }

  private readInitialSort(): AppointmentSortOption {
    const raw = this.route.snapshot.queryParamMap.get('sort');
    return raw && (VALID_SORTS as readonly string[]).includes(raw)
      ? (raw as AppointmentSortOption)
      : DEFAULT_SORT;
  }

  private readInitialPageSize(): number {
    const parsed = parsePositiveInt(
      this.route.snapshot.queryParamMap.get('size'),
      DEFAULT_PAGE_SIZE,
    );
    return (VALID_PAGE_SIZES as readonly number[]).includes(parsed) ? parsed : DEFAULT_PAGE_SIZE;
  }

  private compareAppointments(
    a: ClientAppointment,
    b: ClientAppointment,
    sort: AppointmentSortOption,
  ): number {
    switch (sort) {
      case 'dateDesc':
        return b.startMs - a.startMs;
      case 'dateAsc':
        return a.startMs - b.startMs;
      case 'priceDesc':
        return b.price - a.price || b.startMs - a.startMs;
      case 'priceAsc':
        return a.price - b.price || b.startMs - a.startMs;
      case 'smart':
      default: {
        const aActive = a.state === 'upcoming' || a.state === 'in_progress';
        const bActive = b.state === 'upcoming' || b.state === 'in_progress';
        if (aActive && !bActive) return -1;
        if (!aActive && bActive) return 1;
        if (aActive && bActive) return a.startMs - b.startMs;
        return b.startMs - a.startMs;
      }
    }
  }

  private errorMessage(err: unknown, fallbackKey: string): string {
    const fallback = this.transloco.translate(fallbackKey);
    if (!(err instanceof ApiError)) return fallback;
    if (err.message && !err.message.startsWith('ERRORS.')) return err.message;
    return fallback;
  }
}
