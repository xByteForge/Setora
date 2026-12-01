import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from './api.config';

@Injectable({ providedIn: 'root' })
export class FavoriteApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  /** GET /api/favorites */
  getIds(): Observable<number[]> {
    return this.http.get<number[]>(`${this.base}/favorites`);
  }

  /** POST /api/favorites/{businessId} */
  add(businessId: number): Observable<void> {
    return this.http.post<void>(`${this.base}/favorites/${businessId}`, null);
  }

  /** DELETE /api/favorites/{businessId} */
  remove(businessId: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/favorites/${businessId}`);
  }
}