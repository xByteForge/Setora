import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from './api.config';
import { BusinessTransfer } from '../ui-models/business-transfers.model';

@Injectable({ providedIn: 'root' })
export class BusinessTransferApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  /** POST /api/businesses/{businessId}/transfers */
  create(businessId: number, email: string): Observable<BusinessTransfer> {
    return this.http.post<BusinessTransfer>(`${this.base}/businesses/${businessId}/transfers`, {
      email,
    });
  }

  /** GET /api/businesses/{businessId}/transfers/pending (204 → null) */
  getPendingForBusiness(businessId: number): Observable<BusinessTransfer | null> {
    return this.http.get<BusinessTransfer | null>(
      `${this.base}/businesses/${businessId}/transfers/pending`,
    );
  }

  /** GET /api/business-transfers/{id} */
  getById(id: number): Observable<BusinessTransfer> {
    return this.http.get<BusinessTransfer>(`${this.base}/business-transfers/${id}`);
  }

  /** POST /api/business-transfers/{id}/accept */
  accept(id: number): Observable<BusinessTransfer> {
    return this.http.post<BusinessTransfer>(`${this.base}/business-transfers/${id}/accept`, null);
  }

  /** POST /api/business-transfers/{id}/decline */
  decline(id: number): Observable<BusinessTransfer> {
    return this.http.post<BusinessTransfer>(`${this.base}/business-transfers/${id}/decline`, null);
  }

  /** POST /api/business-transfers/{id}/cancel */
  cancel(id: number): Observable<BusinessTransfer> {
    return this.http.post<BusinessTransfer>(`${this.base}/business-transfers/${id}/cancel`, null);
  }
}
