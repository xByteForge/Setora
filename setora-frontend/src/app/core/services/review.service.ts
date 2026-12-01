import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, Observable, of } from 'rxjs';
import { API_BASE_URL } from '../api/api.config';
import {
  EMPTY_REVIEW_SUMMARY,
  NewReview,
  Review,
  ReviewSummary,
} from '../ui-models/business-detail-view.model';

@Injectable({ providedIn: 'root' })
export class ReviewService {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  // TODO: backend. Propus: GET /api/businesses/{id}/reviews/summary
  getSummary(businessId: number): Observable<ReviewSummary> {
    return this.http
      .get<ReviewSummary>(`${this.base}/businesses/${businessId}/reviews/summary`)
      .pipe(catchError(() => of(EMPTY_REVIEW_SUMMARY)));
  }

  // TODO: backend. Propus: GET /api/businesses/{id}/reviews
  getReviews(businessId: number): Observable<Review[]> {
    return this.http
      .get<Review[]>(`${this.base}/businesses/${businessId}/reviews`)
      .pipe(catchError(() => of([] as Review[])));
  }

  // TODO: backend. Propus: POST /api/businesses/{id}/reviews
  create(businessId: number, body: NewReview): Observable<Review> {
    return this.http.post<Review>(`${this.base}/businesses/${businessId}/reviews`, body);
  }
}