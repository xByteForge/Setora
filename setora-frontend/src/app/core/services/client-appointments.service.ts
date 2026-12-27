import { inject, Injectable } from '@angular/core';
import {
  catchError,
  concat,
  concatMap,
  EMPTY,
  forkJoin,
  from,
  map,
  Observable,
  of,
  switchMap,
} from 'rxjs';
import { AppointmentApi, AppointmentApiDto } from '../api/appointment.api';
import { ReviewApi } from '../api/review.api';
import { BusinessService } from './business.service';
import { AppointmentStatus } from '../models/enums/appointment-status.model';
import { PaymentMethod } from '../models/enums/payment-method.model';
import { BusinessDetail } from '../ui-models/business-detail.model';
import { BUSINESS_TIMEZONE, businessLocalToInstant, toIsoDate } from '../utils/date.util';

export type LookbackPeriod = '30d' | '90d' | '180d' | '365d' | 'all';

export type ClientAppointmentState =
  'upcoming' | 'in_progress' | 'completed' | 'cancelled' | 'unavailable';

export interface ClientAppointmentBusinessInfo {
  id: number;
  name: string;
  slug: string;
  categoryName: string | null;
  address: string | null;
  locationName: string | null;
  phone: string | null;
  email: string | null;
  thumbnailUrl: string | null;
  timezone: string;
}

export interface ClientAppointment {
  id: number;
  businessId: number;
  business: ClientAppointmentBusinessInfo | null;
  serviceId: number;
  serviceName: string;
  durationMinutes: number;
  employeeId: number;
  employeeName: string;
  date: string;
  startTime: string;
  endTime: string;
  startIso: string;
  endIso: string;
  startMs: number;
  endMs: number;
  status: AppointmentStatus;
  state: ClientAppointmentState;
  price: number;
  paymentMethod: PaymentMethod | null;
  clientNote: string | null;
  canCancel: boolean;
  canEditNote: boolean;
  canReview: boolean;
  reviewed: boolean;
}

interface CachedBusinessEntry {
  info: ClientAppointmentBusinessInfo;
  expiresAt: number;
}

const LOOKBACK_DAYS: Record<Exclude<LookbackPeriod, 'all'>, number> = {
  '30d': 30,
  '90d': 90,
  '180d': 180,
  '365d': 365,
};

const UPCOMING_HORIZON_DAYS = 3650;
const BUSINESS_CACHE_TTL_MS = 5 * 60_000;
const REVIEW_CLOCK_SKEW_MS = 5 * 60_000;
const BATCH_SIZE = 6;

function normalizeTime(value: string | null | undefined): string {
  if (!value) return '00:00';
  return value.length >= 5 ? value.slice(0, 5) : value;
}

function shiftDays(base: Date, days: number): Date {
  const next = new Date(base.getFullYear(), base.getMonth(), base.getDate());
  next.setDate(next.getDate() + days);
  return next;
}

function chunkIds(ids: number[], size: number): number[][] {
  const chunks: number[][] = [];
  for (let i = 0; i < ids.length; i += size) {
    chunks.push(ids.slice(i, i + size));
  }
  return chunks;
}

function toBusinessInfo(detail: BusinessDetail): ClientAppointmentBusinessInfo {
  return {
    id: detail.id,
    name: detail.name,
    slug: detail.slug,
    categoryName: detail.category?.name ?? null,
    address: detail.location?.address ?? null,
    locationName: detail.location?.locationName ?? null,
    phone: detail.phone ?? null,
    email: detail.email ?? null,
    thumbnailUrl: detail.thumbnailUrl ?? detail.photoUrls?.[0] ?? null,
    timezone: detail.timezone || BUSINESS_TIMEZONE,
  };
}

function computeState(
  status: AppointmentStatus,
  startMs: number,
  endMs: number,
  nowMs: number,
): ClientAppointmentState {
  if (status === 'CANCELLED') return 'cancelled';
  if (status === 'UNAVAILABLE') return 'unavailable';
  if (endMs <= nowMs) return 'completed';
  if (startMs <= nowMs && nowMs < endMs) return 'in_progress';
  return 'upcoming';
}

export function recomputeAppointmentTiming(
  item: ClientAppointment,
  nowMs: number,
): ClientAppointment {
  // If backend confirmed this appointment is reviewable/reviewed, keep it completed.
  const state =
    item.status === 'CONFIRMED' && (item.canReview || item.reviewed)
      ? 'completed'
      : computeState(item.status, item.startMs, item.endMs, nowMs);
  const canCancel = item.status === 'CONFIRMED' && item.startMs > nowMs;
  const canEditNote = item.status === 'CONFIRMED' && item.endMs > nowMs;

  if (item.state === state && item.canCancel === canCancel && item.canEditNote === canEditNote) {
    return item;
  }

  return {
    ...item,
    state,
    canCancel,
    canEditNote,
  };
}

function toClientAppointment(
  dto: AppointmentApiDto,
  business: ClientAppointmentBusinessInfo | null,
  unreviewedIds: Set<number>,
  checkedReviewBusinessIds: Set<number>,
  nowMs: number,
): ClientAppointment {
  const timezone = business?.timezone || BUSINESS_TIMEZONE;
  const startTime = normalizeTime(dto.startTime);
  const endTime = normalizeTime(dto.endTime);
  const startIso = businessLocalToInstant(dto.date, startTime, timezone);
  const endIso = businessLocalToInstant(dto.date, endTime, timezone);
  const startMs = Date.parse(startIso);
  const endMs = Date.parse(endIso);

  const serverSaysUnreviewed = dto.status === 'CONFIRMED' && unreviewedIds.has(dto.id);
  const state = serverSaysUnreviewed
    ? 'completed'
    : computeState(dto.status, startMs, endMs, nowMs);
  const isCompleted = state === 'completed';
  const canReview = serverSaysUnreviewed;
  const reviewed = isCompleted && !canReview && checkedReviewBusinessIds.has(dto.businessId);

  return {
    id: dto.id,
    businessId: dto.businessId,
    business,
    serviceId: dto.serviceId,
    serviceName: dto.serviceName,
    durationMinutes: dto.durationMinutes,
    employeeId: dto.employeeId,
    employeeName: dto.employeeName,
    date: dto.date,
    startTime,
    endTime,
    startIso,
    endIso,
    startMs,
    endMs,
    status: dto.status,
    state,
    price: Number(dto.price ?? 0),
    paymentMethod: dto.paymentMethod ?? null,
    clientNote: dto.clientNote?.trim() ? dto.clientNote.trim() : null,
    canCancel: dto.status === 'CONFIRMED' && startMs > nowMs,
    canEditNote: dto.status === 'CONFIRMED' && endMs > nowMs,
    canReview,
    reviewed,
  };
}

@Injectable({ providedIn: 'root' })
export class ClientAppointmentsService {
  private readonly appointmentApi = inject(AppointmentApi);
  private readonly businessService = inject(BusinessService);
  private readonly reviewApi = inject(ReviewApi);

  private readonly businessCache = new Map<number, CachedBusinessEntry>();

  loadForClient(clientId: number, lookback: LookbackPeriod): Observable<ClientAppointment[]> {
    const query = this.buildQuery(clientId, lookback);

    return this.appointmentApi.getAppointments(query).pipe(
      switchMap((dtos) => {
        if (dtos.length === 0) return of([] as ClientAppointment[]);

        const nowMs = Date.now();
        const unreviewedIds = new Set<number>();
        const checkedReviewBusinessIds = new Set<number>();

        const buildSnapshot = () => {
          const snapshotNow = Date.now();
          return dtos.map((dto) =>
            toClientAppointment(
              dto,
              this.getCachedBusiness(dto.businessId),
              unreviewedIds,
              checkedReviewBusinessIds,
              snapshotNow,
            ),
          );
        };

        // Order unique business IDs so upcoming appointments (shown first in smart sort) enrich first.
        const prioritizedDtos = [...dtos].sort((a, b) => {
          const aStart = Date.parse(
            businessLocalToInstant(a.date, normalizeTime(a.startTime), BUSINESS_TIMEZONE),
          );
          const bStart = Date.parse(
            businessLocalToInstant(b.date, normalizeTime(b.startTime), BUSINESS_TIMEZONE),
          );
          const aUp = a.status === 'CONFIRMED' && aStart > nowMs;
          const bUp = b.status === 'CONFIRMED' && bStart > nowMs;
          if (aUp && !bUp) return -1;
          if (!aUp && bUp) return 1;
          return aUp ? aStart - bStart : bStart - aStart;
        });

        const uniqueBusinessIds = Array.from(new Set(prioritizedDtos.map((d) => d.businessId)));
        const missingBusinessIds = uniqueBusinessIds.filter(
          (id) => this.getCachedBusiness(id) === null,
        );

        const initial$ = of(buildSnapshot());

        const businessBatches$ =
          missingBusinessIds.length === 0
            ? EMPTY
            : from(chunkIds(missingBusinessIds, BATCH_SIZE)).pipe(
                concatMap((chunk) => this.fetchBusinessBatch(chunk)),
                map(() => buildSnapshot()),
              );

        const reviewBatches$ = of(null).pipe(
          switchMap(() => {
            const checkNow = Date.now();
            const completedBusinessIds = Array.from(
              new Set(
                prioritizedDtos
                  .filter((dto) => {
                    if (dto.status !== 'CONFIRMED') return false;
                    const tz =
                      this.getCachedBusiness(dto.businessId)?.timezone || BUSINESS_TIMEZONE;
                    const endMs = Date.parse(
                      businessLocalToInstant(dto.date, normalizeTime(dto.endTime), tz),
                    );
                    return endMs <= checkNow + REVIEW_CLOCK_SKEW_MS;
                  })
                  .map((dto) => dto.businessId),
              ),
            );

            if (completedBusinessIds.length === 0) return EMPTY;

            return from(chunkIds(completedBusinessIds, BATCH_SIZE)).pipe(
              concatMap((chunk) => this.fetchUnreviewedBatch(chunk)),
              map((results) => {
                for (const res of results) {
                  if (res.ok) {
                    checkedReviewBusinessIds.add(res.businessId);
                    for (const id of res.ids) unreviewedIds.add(id);
                  }
                }
                return buildSnapshot();
              }),
            );
          }),
        );

        return concat(initial$, businessBatches$, reviewBatches$);
      }),
    );
  }

  refreshAppointmentById(appointmentId: number): Observable<ClientAppointment | null> {
    return this.appointmentApi.getAppointmentById(appointmentId).pipe(
      switchMap((dto) => {
        const cached = this.getCachedBusiness(dto.businessId);
        const business$ = cached
          ? of(cached)
          : this.businessService.getById(dto.businessId).pipe(
              map((detail) => {
                const info = toBusinessInfo(detail);
                this.setCachedBusiness(dto.businessId, info);
                return info;
              }),
              catchError(() => of(null)),
            );

        return business$.pipe(
          map((biz) =>
            toClientAppointment(dto, biz, new Set<number>(), new Set<number>(), Date.now()),
          ),
        );
      }),
      catchError(() => of(null)),
    );
  }

  cancelAppointment(appointmentId: number): Observable<AppointmentApiDto> {
    return this.appointmentApi.cancelAppointment(appointmentId);
  }

  updateClientNote(appointmentId: number, clientNote: string): Observable<AppointmentApiDto> {
    return this.appointmentApi.updateAppointment(appointmentId, { clientNote });
  }

  submitReview(
    businessId: number,
    appointmentId: number,
    rating: number,
    comment: string,
  ): Observable<void> {
    return this.reviewApi
      .create(businessId, {
        appointmentId,
        rating,
        comment: comment.trim(),
      })
      .pipe(map(() => void 0));
  }

  clearBusinessCache(): void {
    this.businessCache.clear();
  }

  private getCachedBusiness(businessId: number): ClientAppointmentBusinessInfo | null {
    const entry = this.businessCache.get(businessId);
    if (!entry) return null;
    if (entry.expiresAt <= Date.now()) {
      this.businessCache.delete(businessId);
      return null;
    }
    return entry.info;
  }

  private setCachedBusiness(businessId: number, info: ClientAppointmentBusinessInfo): void {
    this.businessCache.set(businessId, {
      info,
      expiresAt: Date.now() + BUSINESS_CACHE_TTL_MS,
    });
  }

  private buildQuery(clientId: number, lookback: LookbackPeriod) {
    if (lookback === 'all') {
      return { clientId };
    }
    const today = new Date();
    // Pad by 1 day on the start boundary to avoid UTC vs local midnight clipping on the backend.
    const startDate = toIsoDate(shiftDays(today, -(LOOKBACK_DAYS[lookback] + 1)));
    const endDate = toIsoDate(shiftDays(today, UPCOMING_HORIZON_DAYS));
    return { clientId, startDate, endDate };
  }

  private fetchBusinessBatch(businessIds: number[]): Observable<void> {
    const requests = businessIds.map((id) =>
      this.businessService.getById(id).pipe(
        map((detail) => {
          this.setCachedBusiness(id, toBusinessInfo(detail));
          return true;
        }),
        // Never cache failed responses so transient errors retry on the next load.
        catchError(() => of(false)),
      ),
    );
    return forkJoin(requests).pipe(map(() => void 0));
  }

  private fetchUnreviewedBatch(
    businessIds: number[],
  ): Observable<{ businessId: number; ids: number[]; ok: boolean }[]> {
    const requests = businessIds.map((businessId) =>
      this.reviewApi.getUnreviewedBookingsStrict(businessId).pipe(
        map((items) => ({ businessId, ids: items.map((item) => item.id), ok: true })),
        catchError(() => of({ businessId, ids: [] as number[], ok: false })),
      ),
    );
    return forkJoin(requests);
  }
}
