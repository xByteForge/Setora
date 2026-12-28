import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { TranslocoModule, TranslocoService } from '@ngneat/transloco';
import { LucideRotateCcw, LucideStar } from '@lucide/angular';
import { catchError, EMPTY, map, Subject, switchMap, tap } from 'rxjs';
import { ActionHistoryApi } from '../../core/api/action-history.api';
import {
  ActionHistoryItem,
  ActionHistoryPage,
  FILTER_STYLE,
  FILTER_TYPES,
  ResolvedStyle,
  styleFor,
  typesOf,
} from '../../core/ui-models/action-history.model';
import { ActionIconComponent } from './action-icon/action-icon.component';

const PAGE_SIZE = 10;

interface DetailRow {
  labelKey: string;
  value: string;
  kind: 'text' | 'date';
}

interface DayGroup {
  key: string;
  day: 'today' | 'yesterday' | 'other';
  date: Date;
  items: ActionHistoryItem[];
}

interface HistoryRequest {
  page: number;
  types: string[];
}

const text = (v: unknown): string | null => (typeof v === 'string' && v.trim() !== '' ? v : null);
const num = (v: unknown): number | null => (typeof v === 'number' && Number.isFinite(v) ? v : null);

function minutesOf(hhmm: string | null): number | null {
  if (!hhmm) return null;
  const [h, m] = hhmm.split(':').map(Number);
  return Number.isFinite(h) && Number.isFinite(m) ? h * 60 + m : null;
}

function buildDetails(p: Record<string, unknown>): DetailRow[] {
  const rows: DetailRow[] = [];

  const date = text(p['date']);
  const startTime = text(p['startTime']);
  const startsAt =
    date && startTime ? `${date}T${startTime.slice(0, 5)}` : (text(p['startsAt']) ?? null);
  if (startsAt)
    rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.DATE', value: startsAt, kind: 'date' });

  const startMin = minutesOf(startTime);
  const endMin = minutesOf(text(p['endTime']));
  if (startMin !== null && endMin !== null && endMin > startMin) {
    rows.push({
      labelKey: 'ACTION_HISTORY.DETAILS.DURATION',
      value: `${endMin - startMin} min`,
      kind: 'text',
    });
  }

  const employee = text(p['employeeName']);
  if (employee)
    rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.EMPLOYEE', value: employee, kind: 'text' });

  const client = text(p['clientName']);
  if (client) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.CLIENT', value: client, kind: 'text' });

  const business = text(p['businessName']);
  if (business)
    rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.BUSINESS', value: business, kind: 'text' });

  const fromUser = text(p['fromUserName']);
  if (fromUser)
    rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.OWNER', value: fromUser, kind: 'text' });

  const toUser = text(p['toUserName']);
  if (toUser)
    rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.NEW_OWNER', value: toUser, kind: 'text' });

  const price = num(p['price']);
  if (price !== null)
    rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.PRICE', value: `${price} RON`, kind: 'text' });

  const location = text(p['businessAddress']) ?? text(p['location']);
  if (location)
    rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.LOCATION', value: location, kind: 'text' });

  const note = text(p['clientNote']);
  if (note) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.NOTE', value: note, kind: 'text' });

  const slug = text(p['slug']);
  if (slug) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.SLUG', value: slug, kind: 'text' });

  const amount = num(p['amount']);
  if (amount !== null)
    rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.AMOUNT', value: `${amount} RON`, kind: 'text' });

  return rows;
}

function dayKey(d: Date): string {
  return `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
}

function dayOf(d: Date, now: Date): DayGroup['day'] {
  const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  const that = new Date(d.getFullYear(), d.getMonth(), d.getDate());
  const diff = Math.round((today.getTime() - that.getTime()) / 86_400_000);
  if (diff === 0) return 'today';
  if (diff === 1) return 'yesterday';
  return 'other';
}

function groupByDay(items: ActionHistoryItem[]): DayGroup[] {
  const now = new Date();
  const groups = new Map<string, DayGroup>();

  for (const item of items) {
    const date = new Date(item.occurredAt);
    const key = dayKey(date);
    let group = groups.get(key);
    if (!group) {
      group = { key, day: dayOf(date, now), date, items: [] };
      groups.set(key, group);
    }
    group.items.push(item);
  }

  return [...groups.values()];
}

@Component({
  selector: 'app-action-history',
  standalone: true,
  imports: [TranslocoModule, DatePipe, ActionIconComponent, LucideStar, LucideRotateCcw],
  templateUrl: './action-history.component.html',
  styleUrl: './action-history.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ActionHistoryComponent {
  private readonly api = inject(ActionHistoryApi);
  private readonly destroyRef = inject(DestroyRef);
  private readonly transloco = inject(TranslocoService);
  protected readonly activeLang = toSignal(this.transloco.langChanges$, {
    initialValue: this.transloco.getActiveLang(),
  });

  readonly filterTypes = FILTER_TYPES;
  readonly typeStyle = FILTER_STYLE;
  readonly starSlots = [1, 2, 3, 4, 5];

  readonly items = signal<ActionHistoryItem[]>([]);
  readonly page = signal<ActionHistoryPage | null>(null);
  readonly selected = signal<ReadonlySet<string>>(new Set());
  readonly loading = signal(true);
  readonly loadingMore = signal(false);
  readonly failed = signal(false);

  readonly hasFilter = computed(() => this.selected().size > 0);

  readonly groups = computed(() => groupByDay(this.items()));

  readonly hasMore = computed(() => {
    const p = this.page();
    return p !== null && p.number + 1 < p.totalPages;
  });

  readonly showEmpty = computed(
    () => !this.loading() && !this.failed() && this.items().length === 0,
  );

  private readonly request$ = new Subject<HistoryRequest>();

  constructor() {
    this.request$
      .pipe(
        tap(({ page }) => {
          this.failed.set(false);
          this.loading.set(page === 0);
          this.loadingMore.set(page > 0);
          if (page === 0) {
            this.items.set([]);
            this.page.set(null);
          }
        }),
        switchMap(({ page, types }) =>
          this.api.getHistory(page, PAGE_SIZE, types).pipe(
            map((res) => ({ page, res })),
            catchError(() => {
              this.failed.set(true);
              this.loading.set(false);
              this.loadingMore.set(false);
              return EMPTY;
            }),
          ),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe(({ page, res }) => {
        this.page.set(res);
        this.items.update((list) => (page === 0 ? res.content : [...list, ...res.content]));
        this.loading.set(false);
        this.loadingMore.set(false);
      });

    this.request$.next({ page: 0, types: this.activeTypes() });
  }

  styleFor(type: string): ResolvedStyle {
    return styleFor(type);
  }

  titleOf(item: ActionHistoryItem): string {
    const p = item.payload;
    switch (item.type) {
      case 'REVIEW_CREATED':
        return text(p['businessName']) ?? item.title;
      case 'APPOINTMENT_CREATED':
      case 'APPOINTMENT_UPDATED':
      case 'APPOINTMENT_CANCELLED': {
        const business = text(p['businessName']);
        const service = text(p['serviceName']);
        return business && service ? `${business} · ${service}` : item.title;
      }
      case 'BUSINESS_CREATED':
        return text(p['name']) ?? item.title;
      case 'BUSINESS_TRANSFER_REQUESTED':
      case 'BUSINESS_TRANSFER_ACCEPTED':
      case 'BUSINESS_TRANSFER_DECLINED':
      case 'BUSINESS_TRANSFER_CANCELLED':
        return text(p['businessName']) ?? item.title;
      default:
        return item.title;
    }
  }

  details(item: ActionHistoryItem): DetailRow[] {
    return buildDetails(item.payload);
  }

  isReview(item: ActionHistoryItem): boolean {
    return item.type === 'REVIEW_CREATED';
  }

  ratingOf(item: ActionHistoryItem): number {
    const r = num(item.payload['rating']);
    return r === null ? 0 : Math.min(5, Math.max(0, Math.round(r)));
  }

  commentOf(item: ActionHistoryItem): string | null {
    return text(item.payload['content']) ?? text(item.payload['comment']);
  }

  isSelected(type: string): boolean {
    return this.selected().has(type);
  }

  toggleFilter(type: string): void {
    const next = new Set(this.selected());
    if (next.has(type)) {
      next.delete(type);
    } else {
      next.add(type);
    }
    this.selected.set(next);
    this.request$.next({ page: 0, types: this.activeTypes() });
  }

  resetFilters(): void {
    if (!this.hasFilter()) return;
    this.selected.set(new Set());
    this.request$.next({ page: 0, types: [] });
  }

  loadMore(): void {
    const p = this.page();
    if (!p || !this.hasMore() || this.loadingMore()) return;
    this.request$.next({ page: p.number + 1, types: this.activeTypes() });
  }

  private activeTypes(): string[] {
    return [...this.selected()].flatMap(typesOf);
  }
}
