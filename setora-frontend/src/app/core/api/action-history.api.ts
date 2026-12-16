import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { API_BASE_URL } from './api.config';
import { ActionHistoryItem, ActionHistoryPage } from '../ui-models/action-history.model';

/** Forma PagedModel din Spring: datele de paginare sunt în `page`. */
interface PagedModelResponse {
  content: ActionHistoryItem[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}

@Injectable({ providedIn: 'root' })
export class ActionHistoryApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  /**
   * GET /api/action-history?page=&size=&types=A&types=B
   */
  getHistory(page: number, size = 10, types: string[] = []): Observable<ActionHistoryPage> {
    let params = new HttpParams().set('page', page).set('size', size);
    for (const type of types) {
      params = params.append('types', type);
    }

    return this.http.get<PagedModelResponse>(`${this.base}/action-history`, { params }).pipe(
      map((res) => ({
        content: res.content.map((item) => ({ ...item, payload: item.payload ?? {} })),
        number: res.page.number,
        size: res.page.size,
        totalElements: res.page.totalElements,
        totalPages: res.page.totalPages,
      })),
    );
  }
}
