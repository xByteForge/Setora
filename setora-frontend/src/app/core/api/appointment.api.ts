import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from './api.config';
import { AppointmentStatus } from '../models/enums/appointment-status.model';
import { PaymentMethod } from '../models/enums/payment-method.model';

export interface CreateAppointmentRequest {
  businessId: number;
  serviceId: number;
  employeeId: number;
  clientId: number;
  /** YYYY-MM-DD, ora locală a businessului */
  date: string;
  /** HH:mm, ora locală a businessului */
  startTime: string;
  clientNote: string | null;
}

export interface AppointmentResponse {
  id: number;
  date: string;
  startTime: string;
  endTime: string;
  status: string;
  serviceName: string;
  employeeName: string;
  price: number;
}

export interface AppointmentApiDto {
  id: number;
  businessId: number;
  serviceId: number;
  serviceName: string;
  durationMinutes: number;
  clientId: number | null;
  clientName: string | null;
  clientPhone: string | null;
  clientEmail: string | null;
  employeeId: number;
  employeeName: string;
  date: string;
  startTime: string;
  endTime: string;
  status: AppointmentStatus;
  price: number;
  paymentMethod: PaymentMethod | null;
  clientNote: string | null;
}

export interface AppointmentQueryParams {
  businessId?: number;
  clientId?: number;
  serviceId?: number;
  status?: AppointmentStatus;
  startDate?: string;
  endDate?: string;
}

export interface UpdateAppointmentRequest {
  surname?: string;
  firstname?: string;
  email?: string;
  phoneNumber?: string;
  clientNote?: string;
}

@Injectable({ providedIn: 'root' })
export class AppointmentApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  /** GET /api/appointments */
  getAppointments(query: AppointmentQueryParams = {}): Observable<AppointmentApiDto[]> {
    let params = new HttpParams();
    if (query.businessId != null) params = params.set('businessId', query.businessId);
    if (query.clientId != null) params = params.set('clientId', query.clientId);
    if (query.serviceId != null) params = params.set('serviceId', query.serviceId);
    if (query.status != null) params = params.set('status', query.status);
    if (query.startDate != null && query.endDate != null) {
      params = params.set('startDate', query.startDate).set('endDate', query.endDate);
    }
    return this.http.get<AppointmentApiDto[]>(`${this.base}/appointments`, { params });
  }

  /** GET /api/appointments/{id} */
  getAppointmentById(id: number): Observable<AppointmentApiDto> {
    return this.http.get<AppointmentApiDto>(`${this.base}/appointments/${id}`);
  }

  /** POST /api/appointments */
  createAppointment(body: CreateAppointmentRequest): Observable<AppointmentResponse> {
    return this.http.post<AppointmentResponse>(`${this.base}/appointments`, body);
  }

  /** PATCH /api/appointments/{id}/cancel */
  cancelAppointment(id: number): Observable<AppointmentApiDto> {
    return this.http.patch<AppointmentApiDto>(`${this.base}/appointments/${id}/cancel`, {});
  }

  /** PATCH /api/appointments/{id} */
  updateAppointment(id: number, body: UpdateAppointmentRequest): Observable<AppointmentApiDto> {
    return this.http.patch<AppointmentApiDto>(`${this.base}/appointments/${id}`, body);
  }

  /** GET /api/businesses/{businessId}/availability?date=&serviceId=&employeeId= */
  getAvailableSlots(
    businessId: number,
    date: string,
    serviceId: number,
    employeeId: number,
  ): Observable<string[]> {
    const params = new HttpParams()
      .set('date', date)
      .set('serviceId', serviceId)
      .set('employeeId', employeeId);
    return this.http.get<string[]>(`${this.base}/businesses/${businessId}/availability`, {
      params,
    });
  }
}
