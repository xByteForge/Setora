import { computed, inject, Injectable, signal } from '@angular/core';
import { forkJoin, map, Observable, Subscription, tap } from 'rxjs';
import { NotificationApi } from '../api/notifications.api';
import { badgeLabel, NotificationItem, PREVIEW_SIZE } from '../ui-models/notifications.model';


@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly api = inject(NotificationApi);
  private sub: Subscription | null = null;

  readonly unreadCount = signal(0);
  readonly badge = computed(() => badgeLabel(this.unreadCount()));

  /** Doar notificările necitite, pentru clopoțel. */
  readonly preview = signal<NotificationItem[]>([]);
  readonly previewLoading = signal(false);

  /** Reîncarcă numărul de necitite și cele mai recente necitite. Real-time îl va apela la fiecare notificare. */
  refresh(): void {
    this.sub?.unsubscribe();
    this.previewLoading.set(true);

    this.sub = forkJoin({
      unread: this.api.getUnreadCount(),
      page: this.api.getPage(0, PREVIEW_SIZE, true),
    }).subscribe({
      next: ({ unread, page }) => {
        this.unreadCount.set(unread);
        // Filtrăm și pe client, în caz că backend-ul ignoră unreadOnly.
        this.preview.set(page.content.filter((n) => !n.read).slice(0, PREVIEW_SIZE));
        this.previewLoading.set(false);
      },
      error: () => this.previewLoading.set(false),
    });
  }

  /**
   * Marchează o notificare ca citită. Contorul și lista din clopoțel se actualizează
   * doar după răspunsul serverului. Returnează notificarea marcată, ca pagina să-și actualizeze lista.
   */
  markRead(item: NotificationItem): Observable<NotificationItem> {
    return this.api.markRead(item.id).pipe(
      map(() => ({ ...item, read: true })),
      tap(() => {
        this.unreadCount.update((n) => Math.max(0, n - 1));
        this.preview.update((list) => list.filter((n) => n.id !== item.id));
      }),
    );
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