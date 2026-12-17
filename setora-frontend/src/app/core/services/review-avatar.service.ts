import { inject, Injectable } from '@angular/core';
import { catchError, forkJoin, map, Observable, of, shareReplay } from 'rxjs';
import { UserApi } from '../api/user.api';
import { Review } from '../ui-models/business-detail-view.model';

@Injectable({ providedIn: 'root' })
export class ReviewAvatarService {
  private readonly users = inject(UserApi);

  /** O singură cerere per utilizator, indiferent câte recenzii are. */
  private readonly cache = new Map<number, Observable<string | null>>();
  private readonly objectUrls: string[] = [];

  /** Adaugă authorAvatarUrl la fiecare recenzie. Lipsa avatarului înseamnă null. */
  attach(reviews: Review[]): Observable<Review[]> {
    const ids = [...new Set(reviews.map((r) => r.authorUserId))];
    if (ids.length === 0) return of([]);

    return forkJoin(
      ids.map((id) => this.avatarFor(id).pipe(map((url) => [id, url] as const))),
    ).pipe(
      map((pairs) => {
        const byUser = new Map(pairs);
        return reviews.map((r) => ({ ...r, authorAvatarUrl: byUser.get(r.authorUserId) ?? null }));
      }),
    );
  }

  /** Eliberează URL-urile locale, de apelat la distrugerea paginii. */
  release(): void {
    this.objectUrls.forEach((u) => URL.revokeObjectURL(u));
    this.objectUrls.length = 0;
    this.cache.clear();
  }

  private avatarFor(userId: number): Observable<string | null> {
    let cached = this.cache.get(userId);
    if (!cached) {
      cached = this.users.getAvatar(userId).pipe(
        map((blob) => {
          const url = URL.createObjectURL(blob);
          this.objectUrls.push(url);
          return url;
        }),
        catchError(() => of(null)), // 404 = fără avatar
        shareReplay(1),
      );
      this.cache.set(userId, cached);
    }
    return cached;
  }
}
