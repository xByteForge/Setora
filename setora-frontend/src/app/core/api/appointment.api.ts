import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, Observable, of } from 'rxjs';
import { API_BASE_URL } from './api.config';

export interface CreateAppointmentRequest {
  businessId: number;
  serviceId: number;
  employeeId: number;
  startTime: string;
}

@Injectable({ providedIn: 'root' })
export class AppointmentApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  /** TODO backend: POST /api/appointments */
  createAppointment(body: CreateAppointmentRequest): Observable<unknown> {
    return this.http.post(`${this.base}/appointments`, body);
  }

  /**
   * TODO backend: GET /api/employees/{id}/slots?date=YYYY-MM-DD
   * Returnează orele libere, de forma "HH:mm". Până există, returnează listă goală.
   */
  getAvailableSlots(employeeId: number, date: string): Observable<string[]> {
    const params = new HttpParams().set('date', date);
    return this.http
      .get<string[]>(`${this.base}/employees/${employeeId}/slots`, { params })
      .pipe(catchError(() => of([] as string[])));
  }
}