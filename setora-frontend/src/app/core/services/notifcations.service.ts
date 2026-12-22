import { computed, inject, Injectable, signal } from '@angular/core';
import { Client, IMessage } from '@stomp/stompjs';
import { forkJoin, map, Observable, Subject, Subscription, tap } from 'rxjs';
import { API_BASE_URL } from '../api/api.config';
import { AuthService } from './auth.service';
import { NotificationApi } from '../api/notifications.api';
import { NotificationItem, badgeLabel, PREVIEW_SIZE } from '../ui-models/notifications.model';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly api = inject(NotificationApi);
  private readonly auth = inject(AuthService);
  private readonly apiBase = inject(API_BASE_URL);

  private sub: Subscription | null = null;
  private client: Client | null = null;

  
  readonly received$ = new Subject<NotificationItem>();

  readonly unreadCount = signal(0);
  readonly badge = computed(() => badgeLabel(this.unreadCount()));

  readonly preview = signal<NotificationItem[]>([]);
  readonly previewLoading = signal(false);


  refresh(): void {
    this.sub?.unsubscribe();
    this.previewLoading.set(true);

    this.sub = forkJoin({
      unread: this.api.getUnreadCount(),
      page: this.api.getPage(0, PREVIEW_SIZE, true),
    }).subscribe({
      next: ({ unread, page }) => {
        this.unreadCount.set(unread);
        this.preview.set(page.content.filter((n) => !n.read).slice(0, PREVIEW_SIZE));
        this.previewLoading.set(false);
      },
      error: () => this.previewLoading.set(false),
    });
  }


  connect(): void {
    if (this.client) return;

    this.client = new Client({
      brokerURL: this.apiBase.replace(/^http/, 'ws').replace(/\/api$/, '') + '/ws',
      reconnectDelay: 5000,
      beforeConnect: () => {

        const token = this.auth.accessToken();
        this.client!.connectHeaders = token ? { Authorization: `Bearer ${token}` } : {};
      },
      onConnect: () => {
        this.client!.subscribe('/user/queue/notifications', (msg: IMessage) =>
          this.onPush(JSON.parse(msg.body) as NotificationItem),
        );
        this.refresh();
      },
    });

    this.client.activate();
  }

  disconnect(): void {
    this.client?.deactivate();
    this.client = null;
  }

  markRead(item: NotificationItem): Observable<NotificationItem> {
    return this.api.markRead(item.id).pipe(
      map(() => ({ ...item, read: true })),
      tap(() => {
        this.unreadCount.update((n) => Math.max(0, n - 1));
        this.preview.update((list) => list.filter((n) => n.id !== item.id));
      }),
    );
  }

  reset(): void {
    this.disconnect();
    this.sub?.unsubscribe();
    this.sub = null;
    this.unreadCount.set(0);
    this.preview.set([]);
    this.previewLoading.set(false);
  }

  private onPush(item: NotificationItem): void {
    this.received$.next(item);
    if (item.read) return;

    this.unreadCount.update((n) => n + 1);
    this.preview.update((list) => [item, ...list].slice(0, PREVIEW_SIZE));
  }
}