import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { API_BASE_URL } from './api.config';
import type { ManagedEmployeeResponse } from './business-management.api';

export interface EmployeeCandidate {
  userId: number;
  name: string;
  emailHint: string;
}

@Injectable({ providedIn: 'root' })
export class ExistingUserEmployeeApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  searchCandidates(businessId: number, query: string): Observable<EmployeeCandidate[]> {
    const params = new HttpParams().set('q', query);
    return this.http.get<EmployeeCandidate[]>(
      `${this.base}/businesses/${businessId}/employee-candidates`,
      { params },
    );
  }

  linkExistingUser(
    businessId: number,
    userId: number,
    employmentRole: string,
  ): Observable<ManagedEmployeeResponse> {
    return this.http.post<ManagedEmployeeResponse>(
      `${this.base}/businesses/${businessId}/employees`,
      { userId, employmentRole },
    );
  }
}
