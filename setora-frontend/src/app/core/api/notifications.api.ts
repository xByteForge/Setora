import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { API_BASE_URL } from './api.config';
import { NotificationItem, NotificationPage, NotificationPreference } from '../ui-models/notifications.model';


/** Forma PagedModel din Spring: datele de paginare sunt în `page`. */
interface PagedModelResponse {
  content: NotificationItem[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}

@Injectable({ providedIn: 'root' })
export class NotificationApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  /** GET /api/notifications?page=&size=&unreadOnly= */
/** GET /api/notifications?page=&size=&unreadOnly= */
getPage(page: number, size: number, unreadOnly = false): Observable<NotificationPage> {
  let params = new HttpParams().set('page', page).set('size', size);
  if (unreadOnly) {
    params = params.set('unreadOnly', true);
  }

  return this.http
    .get<PagedModelResponse>(`${this.base}/notifications`, { params })
    .pipe(
      map((res) => ({
        content: res.content,
        number: res.page.number,
        size: res.page.size,
        totalElements: res.page.totalElements,
        totalPages: res.page.totalPages,
      })),
    );
}

  /** GET /api/notifications/unread-count */
  getUnreadCount(): Observable<number> {
    return this.http.get<number>(`${this.base}/notifications/unread-count`);
  }

  /** PATCH /api/notifications/{id}/read */
  markRead(id: number): Observable<NotificationItem> {
    return this.http.patch<NotificationItem>(`${this.base}/notifications/${id}/read`, null);
  }

  /** GET /api/notifications/preferences */
  getPreferences(): Observable<NotificationPreference[]> {
    return this.http.get<NotificationPreference[]>(`${this.base}/notifications/preferences`);
  }

  /** PUT /api/notifications/preferences */
  updatePreferences(prefs: NotificationPreference[]): Observable<NotificationPreference[]> {
    return this.http.put<NotificationPreference[]>(`${this.base}/notifications/preferences`, prefs);
  }
}