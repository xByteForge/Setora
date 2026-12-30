import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, map, Observable, of } from 'rxjs';
import { API_BASE_URL } from './api.config';
import {
  EMPTY_REVIEW_SUMMARY,
  NewReview,
  Review,
  ReviewPage,
  ReviewableBooking,
  ReviewSummary,
  ReviewTranslation,
} from '../ui-models/business-detail-view.model';

interface PagedModelResponse<T> {
  content: T[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}

interface ReviewsSummaryResponse {
  total: number;
  average: number;
  nrRatingsPerStar: Record<string, number>;
}

interface ReviewResponse {
  id: number;
  appointmentId: number;
  appointmentDate: string;
  rating: number;
  content: string | null;
  publishedAt: string;
  userId: number;
  userName: string;
  serviceId: number;
  serviceName: string;
  employeeId: number;
  employeeName: string;
}

const REVIEWS_PAGE_SIZE = 4;

function toReview(r: ReviewResponse): Review {
  return {
    id: r.id,
    authorUserId: r.userId,
    authorName: r.userName,
    authorUsername: null,
    authorAvatarUrl: null,
    rating: r.rating,
    comment: r.content ?? '',
    createdAt: r.publishedAt,
    serviceName: r.serviceName,
    employeeName: r.employeeName,
  };
}

function toSummary(res: ReviewsSummaryResponse): ReviewSummary {
  const count = (star: 1 | 2 | 3 | 4 | 5): number => res.nrRatingsPerStar?.[String(star)] ?? 0;

  return {
    total: res.total,
    average: Math.round(res.average * 10) / 10,
    distribution: {
      1: count(1),
      2: count(2),
      3: count(3),
      4: count(4),
      5: count(5),
    },
  };
}

@Injectable({ providedIn: 'root' })
export class ReviewApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  /** GET /api/reviews/{businessId}/summary. */
  getSummary(businessId: number): Observable<ReviewSummary> {
    return this.http.get<ReviewsSummaryResponse>(`${this.base}/reviews/${businessId}/summary`).pipe(
      map(toSummary),
      catchError(() => of(EMPTY_REVIEW_SUMMARY)),
    );
  }

  /** GET /api/reviews/{businessId}?page=&size= */
  getReviews(businessId: number, page: number, size = REVIEWS_PAGE_SIZE): Observable<ReviewPage> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http
      .get<PagedModelResponse<ReviewResponse>>(`${this.base}/reviews/${businessId}`, { params })
      .pipe(
        map((res) => ({
          content: res.content.map(toReview),
          totalElements: res.page.totalElements,
          totalPages: res.page.totalPages,
          number: res.page.number,
          size: res.page.size,
        })),
      );
  }

  /** GET /api/reviews/{businessId}/unreviewed-bookings. */
  getUnreviewedBookings(businessId: number): Observable<ReviewableBooking[]> {
    return this.getUnreviewedBookingsStrict(businessId).pipe(
      catchError(() => of([] as ReviewableBooking[])),
    );
  }

  /** GET /api/reviews/{businessId}/unreviewed-bookings without swallowing errors. */
  getUnreviewedBookingsStrict(businessId: number): Observable<ReviewableBooking[]> {
    return this.http.get<ReviewableBooking[]>(
      `${this.base}/reviews/${businessId}/unreviewed-bookings`,
    );
  }

  /** POST /api/reviews */
  create(businessId: number, review: NewReview): Observable<Review> {
    return this.http
      .post<ReviewResponse>(`${this.base}/reviews`, {
        businessId,
        appointmentId: review.appointmentId,
        rating: review.rating,
        content: review.comment,
      })
      .pipe(map(toReview));
  }

  /** GET /api/reviews/{reviewId}/translation?lang= */
  translate(reviewId: number, lang: string): Observable<ReviewTranslation> {
    const params = new HttpParams().set('lang', lang);
    return this.http.get<ReviewTranslation>(`${this.base}/reviews/${reviewId}/translation`, {
      params,
    });
  }

  /** DELETE /api/reviews/{reviewId}. */
  delete(reviewId: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/reviews/${reviewId}`);
  }
}
