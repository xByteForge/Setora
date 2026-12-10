import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideStar } from '@lucide/angular';
import { ActionHistoryApi } from '../../core/api/action-history.api';
import {
  ActionHistoryItem,
  ActionHistoryPage,
  FILTER_TYPES,
  ResolvedStyle,
  styleFor,
  TYPE_STYLE,
} from '../../core/ui-models/action-history.model';
import { ActionIconComponent } from './action-icon/action-icon.component';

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

const text = (v: unknown): string | null => (typeof v === 'string' && v.trim() !== '' ? v : null);
const num = (v: unknown): number | null => (typeof v === 'number' && Number.isFinite(v) ? v : null);

/** "09:30" sau "09:30:00" → minute de la miezul nopții. */
function minutesOf(hhmm: string | null): number | null {
  if (!hhmm) return null;
  const [h, m] = hhmm.split(':').map(Number);
  return Number.isFinite(h) && Number.isFinite(m) ? h * 60 + m : null;
}

/** Rândurile de detalii, citite din payload-ul real trimis de backend. Lipsurile sunt omise. */
function buildDetails(p: Record<string, unknown>): DetailRow[] {
  const rows: DetailRow[] = [];

  // Programare: date + startTime formează data și ora de început (ora locală a businessului).
  const date = text(p['date']);
  const startTime = text(p['startTime']);
  const startsAt =
    date && startTime ? `${date}T${startTime.slice(0, 5)}` : (text(p['startsAt']) ?? null);
  if (startsAt) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.DATE', value: startsAt, kind: 'date' });

  // Durata: diferența dintre endTime și startTime.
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
  if (employee) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.EMPLOYEE', value: employee, kind: 'text' });

  const client = text(p['clientName']);
  if (client) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.CLIENT', value: client, kind: 'text' });

  const business = text(p['businessName']);
  if (business) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.BUSINESS', value: business, kind: 'text' });

  const price = num(p['price']);
  if (price !== null) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.PRICE', value: `${price} RON`, kind: 'text' });

  const location = text(p['businessAddress']) ?? text(p['location']);
  if (location) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.LOCATION', value: location, kind: 'text' });

  const note = text(p['clientNote']);
  if (note) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.NOTE', value: note, kind: 'text' });

  // Business înregistrat.
  const slug = text(p['slug']);
  if (slug) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.SLUG', value: slug, kind: 'text' });

  // Rambursare.
  const amount = num(p['amount']);
  if (amount !== null) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.AMOUNT', value: `${amount} RON`, kind: 'text' });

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

/** Grupează după zi, în ordinea în care vin din backend (cele mai noi primele). */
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
  imports: [TranslocoModule, DatePipe, ActionIconComponent, LucideStar],
  templateUrl: './action-history.component.html',
  styleUrl: './action-history.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ActionHistoryComponent {
  private readonly api = inject(ActionHistoryApi);
  private readonly destroyRef = inject(DestroyRef);

  readonly filterTypes = FILTER_TYPES;
  readonly typeStyle = TYPE_STYLE;
  readonly starSlots = [1, 2, 3, 4, 5];

  readonly items = signal<ActionHistoryItem[]>([]);
  readonly page = signal<ActionHistoryPage | null>(null);
  readonly loading = signal(true);
  readonly loadingMore = signal(false);
  readonly failed = signal(false);

  readonly groups = computed(() => groupByDay(this.items()));

  readonly hasMore = computed(() => {
    const p = this.page();
    return p !== null && p.number + 1 < p.totalPages;
  });

  readonly showEmpty = computed(
    () => !this.loading() && !this.failed() && this.items().length === 0,
  );

  constructor() {
    this.fetch(0);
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

  loadMore(): void {
    const p = this.page();
    if (!p || !this.hasMore() || this.loadingMore()) return;
    this.fetch(p.number + 1);
  }

  private fetch(page: number): void {
    if (page === 0) {
      this.loading.set(true);
    } else {
      this.loadingMore.set(true);
    }
    this.failed.set(false);

    this.api
      .getHistory(page)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (res) => {
          this.page.set(res);
          this.items.update((list) => (page === 0 ? res.content : [...list, ...res.content]));
          this.loading.set(false);
          this.loadingMore.set(false);
        },
        error: () => {
          this.failed.set(true);
          this.loading.set(false);
          this.loadingMore.set(false);
        },
      });
  }
}