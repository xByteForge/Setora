import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslocoModule, TranslocoService } from '@ngneat/transloco';
import { Router } from '@angular/router';
import { LucideArrowRight, LucideCheck } from '@lucide/angular';
import { finalize } from 'rxjs';
import { NotificationIconComponent } from '../../core/layout/notification-icon/notification-icon.component';
import { NotificationApi } from '../../core/api/notifications.api';
import { NotificationService } from '../../core/services/notifcations.service';
import {
  linkFor,
  NotificationItem,
  NotificationPage,
  PAGE_SIZE,
} from '../../core/ui-models/notifications.model';
import { toSignal } from '@angular/core/rxjs-interop';

interface DayGroup {
  key: string;
  label: 'today' | 'yesterday' | 'other';
  date: Date;
  items: NotificationItem[];
}

function dayStart(d: Date): number {
  return new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime();
}

function groupByDay(items: NotificationItem[], now = new Date()): DayGroup[] {
  const today = dayStart(now);
  const groups = new Map<number, DayGroup>();

  for (const item of items) {
    const date = new Date(item.createdAt);
    const start = dayStart(date);
    let group = groups.get(start);
    if (!group) {
      const diff = Math.round((today - start) / 86_400_000);
      const label = diff === 0 ? 'today' : diff === 1 ? 'yesterday' : 'other';
      group = { key: String(start), label, date, items: [] };
      groups.set(start, group);
    }
    group.items.push(item);
  }

  return [...groups.values()];
}

@Component({
  selector: 'app-notifications',
  standalone: true,
  imports: [TranslocoModule, DatePipe, LucideArrowRight, LucideCheck, NotificationIconComponent],
  templateUrl: './notifications.component.html',
  styleUrl: './notifications.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NotificationsComponent {
  private readonly api = inject(NotificationApi);
  private readonly notifications = inject(NotificationService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly transloco = inject(TranslocoService);
  protected readonly activeLang = toSignal(this.transloco.langChanges$, {
    initialValue: this.transloco.getActiveLang(),
  });
  private readonly router = inject(Router);

  readonly linkFor = linkFor;

  readonly items = signal<NotificationItem[]>([]);
  readonly page = signal<NotificationPage | null>(null);
  readonly loading = signal(true);
  readonly loadingMore = signal(false);
  readonly failed = signal(false);
  readonly updatingId = signal<number | null>(null);
  readonly markFailed = signal(false);

  readonly groups = computed(() => groupByDay(this.items()));

  readonly hasMore = computed(() => {
    const p = this.page();
    return p !== null && p.number + 1 < p.totalPages;
  });

  constructor() {
    this.fetch(0);
    this.notifications.received$
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((item) => this.items.update((list) => [item, ...list]));
  }

  markRead(item: NotificationItem): void {
    if (item.read || this.updatingId() !== null) return;

    this.updatingId.set(item.id);
    this.markFailed.set(false);

    this.notifications
      .markRead(item)
      .pipe(
        finalize(() => this.updatingId.set(null)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (updated) =>
          this.items.update((list) => list.map((n) => (n.id === updated.id ? updated : n))),
        error: () => this.markFailed.set(true),
      });
  }

  open(item: NotificationItem): void {
    const link = linkFor(item);
    if (!link) return;

    // fără takeUntilDestroyed: cererea trebuie să termine și după ce pagina se închide
    if (!item.read) this.notifications.markRead(item).subscribe();
    void this.router.navigateByUrl(link);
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
      .getPage(page, PAGE_SIZE)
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
