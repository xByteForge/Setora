import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, map, Observable, of } from 'rxjs';
import { API_BASE_URL } from '../api/api.config';
import {
  EMPTY_REVIEW_SUMMARY,
  NewReview,
  Review,
  ReviewPage,
  ReviewableBooking,
  ReviewSummary,
} from '../ui-models/business-detail-view.model';

/** Forma reală a PagedModel din Spring: datele de paginare sunt în `page`. */
interface PagedModelResponse<T> {
  content: T[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}

/** ReviewResponseDto din backend. */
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

const DEFAULT_PAGE_SIZE = 10;

function toReview(r: ReviewResponse): Review {
  return {
    id: r.id,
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

@Injectable({ providedIn: 'root' })
export class ReviewService {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  
  getSummary(_businessId: number): Observable<ReviewSummary> {
    return of(EMPTY_REVIEW_SUMMARY);
  }

  /** GET /api/reviews/{businessId}?page=&size= (pagina e 0-based) */
  getReviews(businessId: number, page: number, size = DEFAULT_PAGE_SIZE): Observable<ReviewPage> {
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

  /** GET /api/reviews/{businessId}/unreviewed-bookings. Opțional: la eroare, listă goală. */
  getUnreviewedBookings(businessId: number): Observable<ReviewableBooking[]> {
    return this.http
      .get<ReviewableBooking[]>(`${this.base}/reviews/${businessId}/unreviewed-bookings`)
      .pipe(catchError(() => of([] as ReviewableBooking[])));
  }

  /** POST /api/reviews. Corpul conține businessId, appointmentId, rating și content. */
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

  /** DELETE /api/reviews/{reviewId}. Încă fără buton în UI. */
  delete(reviewId: number): Observable<void> {
    return this.http.delete<void>(`${this.base}/reviews/${reviewId}`);
  }
}