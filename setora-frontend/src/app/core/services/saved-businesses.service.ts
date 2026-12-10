import { inject, Injectable } from '@angular/core';
import { catchError, map, Observable, of } from 'rxjs';
import { FavoriteApi } from '../api/favourite.api';
import { PreferredBusiness } from '../ui-models/preffered-business.model';
import { PageResult } from '../ui-models/page-result.model';
import { BusinessListItem } from '../ui-models/business-list-item.model';
import { resolveBusinessAssets } from '../utils/asset-url.util';

@Injectable({ providedIn: 'root' })
export class SavedBusinessesService {
  private readonly favoriteApi = inject(FavoriteApi);

  // Folosește business-urile salvate din /api/preferred-businesses și le paginează pe frontend
  getSaved(
    _userId: number,
    ids: ReadonlySet<number>,
    page: number,
    size: number,
  ): Observable<PageResult<BusinessListItem>> {
    return this.favoriteApi.getAll().pipe(
      map((items) => {
        const all = items
          .filter((item) => ids.has(item.business.id))
          .map((item) => this.toListItem(item));
        const start = (page - 1) * size;
        return {
          content: all.slice(start, start + size),
          totalElements: all.length,
          totalPages: Math.max(1, Math.ceil(all.length / size)),
          number: page - 1,
          size,
        };
      }),
      catchError(() =>
        of({
          content: [],
          totalElements: 0,
          totalPages: 0,
          number: 0,
          size,
        }),
      ),
    );
  }

  private toListItem(item: PreferredBusiness): BusinessListItem {
    const b = item.business;
    return resolveBusinessAssets({
      id: b.id,
      ownerId: 0,
      name: b.name,
      slug: b.slug,
      category: b.category,
      city: b.city,
      minPrice: b.minPrice ?? 0,
      description: null,
      location: { locationName: '' } as BusinessListItem['location'],
      phone: null,
      email: '',
      timezone: '',
      createdAt: '',
      photoUrls: [],
      thumbnailUrl: b.thumbnailUrl,
      tags: [],
    });
  }
}
