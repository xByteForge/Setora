import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from './api.config';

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

@Injectable({ providedIn: 'root' })
export class AppointmentApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  /** POST /api/appointments. Răspunde 201 cu programarea creată. */
  createAppointment(body: CreateAppointmentRequest): Observable<AppointmentResponse> {
    return this.http.post<AppointmentResponse>(`${this.base}/appointments`, body);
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