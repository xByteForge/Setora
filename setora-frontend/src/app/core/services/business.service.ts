import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { map, Observable, tap } from 'rxjs';
import { API_BASE_URL } from '../api/api.config';
import { resolveAssetUrl, resolveBusinessAssets } from '../utils/asset-url.util';
import { Business } from '../models/business.model';
import { CreateBusinessRequest, SlugAvailabilityResponse } from '../models/business-registration';
import { PageResult } from '../ui-models/page-result.model';
import { BusinessListItem } from '../ui-models/business-list-item.model';
import { BusinessDetail } from '../ui-models/business-detail.model';

@Injectable({ providedIn: 'root' })
export class BusinessService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);
  private readonly apiUrl = `${this.baseUrl}/businesses`;

  readonly current = signal<Business | null>(null);
  readonly ownedRefreshTrigger = signal(0);

  setCurrent(business: Business | null): void {
    this.current.set(business);
  }

  refreshOwned(): void {
    this.ownedRefreshTrigger.update((v) => v + 1);
  }

  getMyBusinesses(page: number, size: number): Observable<PageResult<BusinessListItem>> {
    const params = new HttpParams()
      .set('page', Math.max(0, page - 1))
      .set('size', size)
      .set('sortBy', 'NEWEST');

    return this.http.get<PageResult<BusinessListItem>>(`${this.apiUrl}/me`, { params }).pipe(
      map((res) => ({
        ...res,
        content: res.content.map((item) => resolveBusinessAssets(item)),
      })),
    );
  }

  getById(id: number): Observable<BusinessDetail> {
    return this.http
      .get<BusinessDetail>(`${this.apiUrl}/${id}`)
      .pipe(map((detail) => resolveBusinessAssets(detail)));
  }

  updateOwnedBusiness(id: number, updated: Omit<Business, 'id' | 'ownerId' | 'createdAt'>): void {
    const current = this.current();
    if (current && current.id === id) {
      this.current.set({ ...current, ...updated });
    }
  }

  checkSlugAvailability(slug: string): Observable<SlugAvailabilityResponse> {
    const params = new HttpParams().set('slug', slug);
    return this.http.get<SlugAvailabilityResponse>(`${this.apiUrl}/slug-available`, { params });
  }

  createBusiness(payload: CreateBusinessRequest, photos: File[]): Observable<Business> {
    const formData = new FormData();
    formData.append('data', new Blob([JSON.stringify(payload)], { type: 'application/json' }));
    for (const file of photos) {
      formData.append('photos', file, file.name);
    }

    return this.http.post<Business>(this.apiUrl, formData).pipe(
      map((created) => ({
        ...created,
        thumbnailUrl: resolveAssetUrl(created.thumbnailUrl),
        photoUrls: created.photoUrls.map((url) => resolveAssetUrl(url)!),
      })),
      tap((created) => {
        this.setCurrent(created);
        this.refreshOwned();
      }),
    );
  }
}
