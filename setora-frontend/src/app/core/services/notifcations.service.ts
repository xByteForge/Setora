import { computed, inject, Injectable, signal } from '@angular/core';
import { forkJoin, Subscription } from 'rxjs';
import { NotificationApi } from '../api/notifications.api';
import { badgeLabel, NotificationItem, PREVIEW_SIZE } from '../ui-models/notifications.model';


@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly api = inject(NotificationApi);
  private sub: Subscription | null = null;

  readonly unreadCount = signal(0);
  readonly badge = computed(() => badgeLabel(this.unreadCount()));

  readonly preview = signal<NotificationItem[]>([]);
  readonly previewLoading = signal(false);

  /** Punctul de intrare pentru date. Real-time îl va apela la fiecare notificare primită. */
  refresh(): void {
    this.sub?.unsubscribe();
    this.previewLoading.set(true);

    this.sub = forkJoin({
      unread: this.api.getUnreadCount(),
      page: this.api.getPage(0, PREVIEW_SIZE),
    }).subscribe({
      next: ({ unread, page }) => {
        this.unreadCount.set(unread);
        this.preview.set(page.content.slice(0, PREVIEW_SIZE));
        this.previewLoading.set(false);
      },
      error: () => this.previewLoading.set(false),
    });
  }

  /** Marchează o notificare citită. Contorul scade doar după confirmarea serverului. */
  markRead(item: NotificationItem): void {
    if (item.read) return;

    this.api.markRead(item.id).subscribe({
      next: () => {
        this.unreadCount.update((n) => Math.max(0, n - 1));
        this.preview.update((list) =>
          list.map((n) => (n.id === item.id ? { ...n, read: true } : n)),
        );
      },
    });
  }

  /** Marchează necitite toate itemele date (de ex. cele din pagina deschisă). */
  markVisibleRead(items: NotificationItem[]): void {
    items.filter((n) => !n.read).forEach((n) => this.markRead(n));
  }

  /** La logout: nimic din notificările utilizatorului anterior nu rămâne afișat. */
  reset(): void {
    this.sub?.unsubscribe();
    this.sub = null;
    this.unreadCount.set(0);
    this.preview.set([]);
    this.previewLoading.set(false);
  }
}