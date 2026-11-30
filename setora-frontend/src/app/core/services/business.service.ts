import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { map, Observable, tap } from 'rxjs';
import { API_BASE_URL } from '../api/api.config';
import { resolveAssetUrl } from '../utils/asset-url.util';
import { Business } from '../models/business.model';
import { CreateBusinessRequest, SlugAvailabilityResponse } from '../models/business-registration';

@Injectable({ providedIn: 'root' })
export class BusinessService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = inject(API_BASE_URL);
  private readonly apiUrl = `${this.baseUrl}/businesses`;

  readonly current = signal<Business | null>(null);

  setCurrent(business: Business | null): void {
    this.current.set(business);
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
      tap((created) => this.setCurrent(created)),
    );
  }
}
