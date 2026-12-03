import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { API_BASE_URL } from './api.config';
import { BusinessDetail } from '../ui-models/business-detail.model';
import {
  EmployeeResponse,
  ServiceResponse,
  TeamMember,
} from '../ui-models/business-detail-view.model';

/**
 * Backend-ul trimite căi relative la server: "/uploads/businesses/x.png" sau
 * "uploads/businesses/x.png". Le transformăm în URL-uri către serverul API,
 * altfel <img> le cere de la dev server-ul Angular (4200) și primește 302.
 */
function toMediaUrl(path: string, origin: string): string {
  if (/^https?:\/\//.test(path)) return path;
  return `${origin}${path.startsWith('/') ? path : `/${path}`}`;
}

@Injectable({ providedIn: 'root' })
export class BusinessApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);
  private readonly origin = new URL(this.base).origin;

  /** GET /api/businesses/{id} */
  getById(id: number): Observable<BusinessDetail> {
    return this.http.get<BusinessDetail>(`${this.base}/businesses/${id}`).pipe(
      map((b) => ({
        ...b,
        photoUrls: b.photoUrls.map((p) => toMediaUrl(p, this.origin)),
        thumbnailUrl: b.thumbnailUrl ? toMediaUrl(b.thumbnailUrl, this.origin) : null,
      })),
    );
  }

  /** GET /api/employees?businessId={id} */
  getTeam(businessId: number): Observable<TeamMember[]> {
    return this.http
      .get<EmployeeResponse[]>(`${this.base}/employees`, { params: { businessId } })
      .pipe(map((list) => list.map(toTeamMember)));
  }

  /** GET /api/services?businessId={id} */
  getServices(businessId: number): Observable<ServiceResponse[]> {
    return this.http.get<ServiceResponse[]>(`${this.base}/services`, { params: { businessId } });
  }

  /** GET /api/employees/{employeeId}/services */
  getEmployeeServices(employeeId: number): Observable<ServiceResponse[]> {
    return this.http.get<ServiceResponse[]>(`${this.base}/employees/${employeeId}/services`);
  }
}

function toTeamMember(e: EmployeeResponse): TeamMember {
  return {
    id: e.id,
    name: e.name,
    roleLabel: e.employmentRole ?? '',
    bio: '',
    yearsOfExperience: null,
    avatarUrl: null,
  };
}
