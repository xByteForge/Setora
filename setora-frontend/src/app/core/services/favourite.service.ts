import { inject, Injectable, signal } from '@angular/core';
import { catchError, map, Observable, of, tap } from 'rxjs';
import { FavoriteApi } from '../api/favourite.api';


@Injectable({ providedIn: 'root' })
export class FavoriteService {
  private readonly api = inject(FavoriteApi);
  private readonly ids = signal<ReadonlySet<number>>(new Set());

  isFavorite(businessId: number): boolean {
    return this.ids().has(businessId);
  }

  /** Încarcă lista la deschiderea unei pagini. Dacă eșuează, lista rămâne goală. */
  load(): Observable<void> {
    return this.api.getIds().pipe(
      tap((ids) => this.ids.set(new Set(ids))),
      map(() => undefined),
      catchError(() => of(undefined)),
    );
  }

  /** Actualizare optimistă: schimbă imediat, revine dacă serverul răspunde cu eroare. */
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

    const request = wasSaved ? this.api.remove(businessId) : this.api.add(businessId);
    request.subscribe({ error: () => this.ids.set(previous) });
  }

  /** Apelat la logout, ca favoritele unui utilizator să nu rămână vizibile pentru următorul. */
  clear(): void {
    this.ids.set(new Set());
  }
}