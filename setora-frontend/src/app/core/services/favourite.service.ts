import { inject, Injectable, signal } from '@angular/core';
import { catchError, map, Observable, of, tap } from 'rxjs';
import { FavoriteApi } from '../api/favourite.api';

@Injectable({ providedIn: 'root' })
export class FavoriteService {
  private readonly api = inject(FavoriteApi);
  private readonly ids = signal<ReadonlySet<number>>(new Set());
  readonly savedIds = this.ids.asReadonly();

  isFavorite(businessId: number): boolean {
    return this.ids().has(businessId);
  }

  load(): Observable<void> {
    return this.api.getIds().pipe(
      tap((ids) => this.ids.set(new Set(ids))),
      map(() => undefined),
      catchError(() => of(undefined)),
    );
  }

  toggle(businessId: number): void {
    const previous = this.ids();
    const next = new Set(previous);
    const wasSaved = previous.has(businessId);

    if (wasSaved) {
      next.delete(businessId);
    } else {
      next.add(businessId);
    }
    this.ids.set(next);

    const request: Observable<unknown> = wasSaved
      ? this.api.remove(businessId)
      : this.api.add(businessId);

    request.subscribe({ error: () => this.ids.set(previous) });
  }

  clear(): void {
    this.ids.set(new Set());
  }
}
