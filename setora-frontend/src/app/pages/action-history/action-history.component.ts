import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslocoModule } from '@ngneat/transloco';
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

/** Construiește rândurile de detalii din payload. Câmpurile lipsă sunt pur și simplu omise. */
function buildDetails(p: Record<string, unknown>): DetailRow[] {
  const rows: DetailRow[] = [];

  const start = text(p['startsAt']) ?? text(p['start']);
  if (start) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.DATE', value: start, kind: 'date' });

  const employee = text(p['employeeName']);
  if (employee) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.EMPLOYEE', value: employee, kind: 'text' });

  const duration = num(p['durationMinutes']);
  if (duration !== null) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.DURATION', value: `${duration} min`, kind: 'text' });

  const price = num(p['price']);
  if (price !== null) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.PRICE', value: `${price} RON`, kind: 'text' });

  const amount = num(p['amount']);
  if (amount !== null) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.AMOUNT', value: `${amount} RON`, kind: 'text' });

  const rating = num(p['rating']);
  if (rating !== null) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.RATING', value: `${rating} / 5`, kind: 'text' });

  const content = text(p['content']) ?? text(p['comment']);
  if (content) rows.push({ labelKey: 'ACTION_HISTORY.DETAILS.CONTENT', value: content, kind: 'text' });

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
  imports: [TranslocoModule, DatePipe, ActionIconComponent],
  templateUrl: './action-history.component.html',
  styleUrl: './action-history.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ActionHistoryComponent {
  private readonly api = inject(ActionHistoryApi);
  private readonly destroyRef = inject(DestroyRef);

  readonly filterTypes = FILTER_TYPES;
  readonly typeStyle = TYPE_STYLE;

  readonly items = signal<ActionHistoryItem[]>([]);
  readonly page = signal<ActionHistoryPage | null>(null);
  readonly selected = signal<ReadonlySet<string>>(new Set());
  readonly loading = signal(true);
  readonly loadingMore = signal(false);
  readonly failed = signal(false);

  readonly hasFilter = computed(() => this.selected().size > 0);

  readonly visible = computed(() => {
    const selected = this.selected();
    return selected.size === 0 ? this.items() : this.items().filter((i) => selected.has(i.type));
  });

  readonly groups = computed(() => groupByDay(this.visible()));

  readonly hasMore = computed(() => {
    const p = this.page();
    return p !== null && p.number + 1 < p.totalPages;
  });

  readonly showEmpty = computed(
    () => !this.loading() && !this.failed() && this.visible().length === 0,
  );

  constructor() {
    this.fetch(0);
  }

  styleFor(type: string): ResolvedStyle {
    return styleFor(type);
  }

  details(item: ActionHistoryItem): DetailRow[] {
    return buildDetails(item.payload);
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
  }

  resetFilters(): void {
    this.selected.set(new Set());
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