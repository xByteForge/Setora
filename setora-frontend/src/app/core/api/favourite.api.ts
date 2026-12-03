import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { API_BASE_URL } from './api.config';
import { PreferredBusiness } from '../ui-models/preffered-business.model';


@Injectable({ providedIn: 'root' })
export class FavoriteApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  /**
   * GET /api/preferred-businesses
   */
  getAll(): Observable<PreferredBusiness[]> {
    return this.http.get<PreferredBusiness[]>(`${this.base}/preferred-businesses`);
  }


  getIds(): Observable<number[]> {
    return this.getAll().pipe(map((list) => list.map((p) => p.business.id)));
  }

  /** POST /api/preferred-businesses/{businessId} */
  add(businessId: number): Observable<PreferredBusiness> {
    return this.http.post<PreferredBusiness>(
      `${this.base}/preferred-businesses/${businessId}`,
      null,
    );
  }

  /** DELETE /api/preferred-businesses/{businessId}. */
  remove(businessId: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/preferred-businesses/${businessId}`);
  }
}