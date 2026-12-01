import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';
import { API_BASE_URL } from './api.config';
import { BusinessDetail } from '../ui-models/business-detail.model';
import { TeamMember } from '../ui-models/business-detail-view.model';

@Injectable({ providedIn: 'root' })
export class BusinessApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  /** GET /api/businesses/{id}. Include serviciile. */
  getById(id: number): Observable<BusinessDetail> {
    return this.http.get<BusinessDetail>(`${this.base}/businesses/${id}`);
  }

  /** GET /api/businesses/{id}/employees */
  getTeam(id: number): Observable<TeamMember[]> {
    return this.http
      .get<unknown[]>(`${this.base}/businesses/${id}/employees`)
      .pipe(map((list) => list.map(toTeamMember)));
  }
}

/** TODO: ajustează câmpurile după EmployeeResponseDto. */
function toTeamMember(e: any): TeamMember {
  return {
    id: e.id,
    name: `${e.firstName} ${e.lastName}`,
    roleLabel: e.role ?? '',
    bio: e.bio ?? '',
    yearsOfExperience: e.yearsOfExperience ?? null,
    avatarUrl: null,
  };
}