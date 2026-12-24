import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { catchError, finalize, map, Observable, of, shareReplay, tap } from 'rxjs';
import { API_BASE_URL } from '../api/api.config';
import { resolveAssetUrl, resolveBusinessAssets } from '../utils/asset-url.util';
import { Business } from '../models/business.model';
import {
  CreateBusinessRequest,
  SlugAvailabilityResponse,
  UpdateBusinessRequest,
} from '../models/business-registration';
import { PageResult } from '../ui-models/page-result.model';
import { BusinessListItem } from '../ui-models/business-list-item.model';
import { BusinessDetail } from '../ui-models/business-detail.model';
import { UserService } from './user.service';

@Injectable({ providedIn: 'root' })
export class BusinessService {
  private readonly http = inject(HttpClient);
  private readonly users = inject(UserService);
  private readonly baseUrl = inject(API_BASE_URL);
  private readonly apiUrl = `${this.baseUrl}/businesses`;

  private readonly ownedCountSignal = signal<number | null>(null);
  private ownedLoadedForUserId: number | null = null;
  private lastCheckedUserId: number | null = null;
  private ownedCheckInFlight$: Observable<boolean> | null = null;

  readonly current = signal<Business | null>(null);
  readonly ownedRefreshTrigger = signal(0);
  readonly ownedCount = this.ownedCountSignal.asReadonly();
  readonly hasOwnedBusinesses = computed(() => (this.ownedCountSignal() ?? 0) > 0);

  setCurrent(business: Business | null): void {
    this.current.set(business);
  }

  refreshOwned(): void {
    this.ownedLoadedForUserId = null;
    this.ownedRefreshTrigger.update((v) => v + 1);
  }

  ensureOwnedStatus(userId: number | null, force = false): Observable<boolean> {
    if (userId === null) {
      this.ownedLoadedForUserId = null;
      this.lastCheckedUserId = null;
      this.ownedCheckInFlight$ = null;
      this.ownedCountSignal.set(null);
      return of(false);
    }

    if (this.lastCheckedUserId !== userId) {
      this.lastCheckedUserId = userId;
      this.ownedLoadedForUserId = null;
      this.ownedCountSignal.set(null);
      this.ownedCheckInFlight$ = null;
    }

    if (!force && this.ownedLoadedForUserId === userId && this.ownedCountSignal() !== null) {
      return of(this.hasOwnedBusinesses());
    }

    if (!force && this.ownedCheckInFlight$) {
      return this.ownedCheckInFlight$;
    }

    const params = new HttpParams().set('page', 0).set('size', 1).set('sortBy', 'NEWEST');

    const req$ = this.http.get<PageResult<BusinessListItem>>(`${this.apiUrl}/me`, { params }).pipe(
      map((res) => {
        this.ownedLoadedForUserId = userId;
        this.ownedCountSignal.set(res.totalElements);
        return res.totalElements > 0;
      }),
      catchError(() => of(this.hasOwnedBusinesses())),
      finalize(() => {
        this.ownedCheckInFlight$ = null;
      }),
      shareReplay(1),
    );

    this.ownedCheckInFlight$ = req$;
    return req$;
  }

  getMyBusinesses(page: number, size: number): Observable<PageResult<BusinessListItem>> {
    const params = new HttpParams()
      .set('page', Math.max(0, page - 1))
      .set('size', size)
      .set('sortBy', 'NEWEST');

    return this.http.get<PageResult<BusinessListItem>>(`${this.apiUrl}/me`, { params }).pipe(
      tap((res) => this.ownedCountSignal.set(res.totalElements)),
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
        this.ownedCountSignal.update((c) => Math.max(1, (c ?? 0) + 1));
        this.refreshOwned();
        // creatorul devine ADMIN în backend: reîncărcăm profilul ca să aibă noul rol
        this.users.loadCurrentUser().subscribe();
      }),
    );
  }

  updateBusiness(
    id: number,
    payload: UpdateBusinessRequest,
    photos: File[],
  ): Observable<BusinessDetail> {
    const formData = new FormData();
    formData.append('data', new Blob([JSON.stringify(payload)], { type: 'application/json' }));
    for (const file of photos) {
      formData.append('photos', file, file.name);
    }

    return this.http.put<BusinessDetail>(`${this.apiUrl}/${id}`, formData).pipe(
      map((updated) => resolveBusinessAssets(updated)),
      tap((updated) => {
        this.setCurrent(updated);
        this.refreshOwned();
      }),
    );
  }

  deleteBusiness(id: number, currentPassword: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`, { body: { currentPassword } }).pipe(
      tap(() => {
        if (this.current()?.id === id) {
          this.setCurrent(null);
        }
        this.ownedCountSignal.update((c) => (c === null ? null : Math.max(0, c - 1)));
        this.refreshOwned();
      }),
    );
  }
}
