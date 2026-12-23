import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { map, Observable } from 'rxjs';

import { API_BASE_URL } from './api.config';
import { PaymentMethod } from '../models/enums/payment-method.model';
import type { ServiceType } from '../models/service-type.model';

export interface ManagementPage<T> {
  content: T[];
  number: number; // backend: is 0-based
  size: number;
  totalElements: number;
  totalPages: number;
}

interface SpringPageResponse<T> {
  content: T[];
  number?: number;
  size?: number;
  totalElements?: number;
  totalPages?: number;
  page?: { number: number; size: number; totalElements: number; totalPages: number };
}

function normalizePage<T>(
  response: SpringPageResponse<T>,
  requestedPage: number,
  requestedSize: number,
): ManagementPage<T> {
  const size = response.page?.size ?? response.size ?? requestedSize;
  const totalElements = response.page?.totalElements ?? response.totalElements ?? 0;

  return {
    content: response.content,
    number: response.page?.number ?? response.number ?? requestedPage,
    size,
    totalElements,
    totalPages: response.page?.totalPages ?? response.totalPages ?? Math.ceil(totalElements / size),
  };
}

export interface ManagedServiceResponse {
  id: number;
  businessId: number;
  name: string;
  description: string | null;
  type: { id: number; name: string; categoryId: number | null } | null;
  price: number;
  durationMinutes: number;
  active: boolean;
  paymentMethod: PaymentMethod;
}

export interface SaveManagedServiceRequest {
  name: string;
  description: string | null;
  price: number;
  durationMinutes: number;
  active: boolean;
  paymentMethod: PaymentMethod;
  serviceTypeId: number | null;
  serviceTypeName: string | null;
}

export interface ManagedEmployeeResponse {
  id: number;
  businessId: number;
  userId: number;
  name: string;
  email: string | null;
  phoneNumber: string | null;
  employmentRole: string | null;
  active: boolean;
  serviceIds: number[];
}

export interface CreateEmployeeUserRequest {
  firstName: string;
  lastName: string;
  username: string;
  email: string;
  phoneNumber: string | null;
  password: string;
  role: 'EMPLOYEE';
}

export interface UpdateEmployeeUserRequest {
  firstName: string;
  lastName: string;
  username: string;
  email: string;
  phoneNumber: string | null;
}

export interface CreateManagedEmployeeRequest {
  user: CreateEmployeeUserRequest;
  employmentRole: string;
}

export interface UpdateManagedEmployeeRequest {
  user?: UpdateEmployeeUserRequest;
  employmentRole?: string;
  active?: boolean;
}

export interface UpdateEmployeeServicesRequest {
  serviceIds: number[];
}

@Injectable({ providedIn: 'root' })
export class BusinessManagementApi {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);

  private businessUrl(businessId: number): string {
    return `${this.base}/businesses/${businessId}`;
  }

  /** GET /api/services/types?categoryId= */
  getServiceTypes(categoryId?: number | null): Observable<ServiceType[]> {
    let params = new HttpParams();
    if (categoryId != null) {
      params = params.set('categoryId', categoryId);
    }
    return this.http.get<ServiceType[]>(`${this.base}/services/types`, { params });
  }

  /** GET /api/businesses/{businessId}/services */
  getAllServices(businessId: number): Observable<ManagedServiceResponse[]> {
    return this.http.get<ManagedServiceResponse[]>(`${this.businessUrl(businessId)}/services`);
  }

  /** GET /api/businesses/{businessId}/services/page?page=&size= */
  getServicesPage(
    businessId: number,
    page: number,
    size: number,
  ): Observable<ManagementPage<ManagedServiceResponse>> {
    const params = new HttpParams().set('page', page).set('size', size);

    return this.http
      .get<SpringPageResponse<ManagedServiceResponse>>(
        `${this.businessUrl(businessId)}/services/page`,
        { params },
      )
      .pipe(map((response) => normalizePage(response, page, size)));
  }

  /** GET /api/businesses/{businessId}/services/{serviceId} */
  getService(businessId: number, serviceId: number): Observable<ManagedServiceResponse> {
    return this.http.get<ManagedServiceResponse>(
      `${this.businessUrl(businessId)}/services/${serviceId}`,
    );
  }

  /** POST /api/businesses/{businessId}/services */
  createService(
    businessId: number,
    request: SaveManagedServiceRequest,
  ): Observable<ManagedServiceResponse> {
    return this.http.post<ManagedServiceResponse>(
      `${this.businessUrl(businessId)}/services`,
      request,
    );
  }

  /** PUT /api/businesses/{businessId}/services/{serviceId} */
  updateService(
    businessId: number,
    serviceId: number,
    request: SaveManagedServiceRequest,
  ): Observable<ManagedServiceResponse> {
    return this.http.put<ManagedServiceResponse>(
      `${this.businessUrl(businessId)}/services/${serviceId}`,
      request,
    );
  }

  /** DELETE /api/businesses/{businessId}/services/{serviceId} */
  deleteService(businessId: number, serviceId: number): Observable<void> {
    return this.http.delete<void>(`${this.businessUrl(businessId)}/services/${serviceId}`);
  }

  /** GET /api/businesses/{businessId}/employees */
  getAllEmployees(businessId: number): Observable<ManagedEmployeeResponse[]> {
    return this.http.get<ManagedEmployeeResponse[]>(`${this.businessUrl(businessId)}/employees`);
  }

  /** GET /api/businesses/{businessId}/employees/page?page=&size= */
  getEmployeesPage(
    businessId: number,
    page: number,
    size: number,
  ): Observable<ManagementPage<ManagedEmployeeResponse>> {
    const params = new HttpParams().set('page', page).set('size', size);

    return this.http
      .get<SpringPageResponse<ManagedEmployeeResponse>>(
        `${this.businessUrl(businessId)}/employees/page`,
        { params },
      )
      .pipe(map((response) => normalizePage(response, page, size)));
  }

  /** GET /api/businesses/{businessId}/employees/{employeeId} */
  getEmployee(businessId: number, employeeId: number): Observable<ManagedEmployeeResponse> {
    return this.http.get<ManagedEmployeeResponse>(
      `${this.businessUrl(businessId)}/employees/${employeeId}`,
    );
  }

  /** POST /api/businesses/{businessId}/employees */
  createEmployee(
    businessId: number,
    request: CreateManagedEmployeeRequest,
  ): Observable<ManagedEmployeeResponse> {
    return this.http.post<ManagedEmployeeResponse>(
      `${this.businessUrl(businessId)}/employees`,
      request,
    );
  }

  /** PUT /api/businesses/{businessId}/employees/{employeeId} */
  updateEmployee(
    businessId: number,
    employeeId: number,
    request: UpdateManagedEmployeeRequest,
  ): Observable<ManagedEmployeeResponse> {
    return this.http.put<ManagedEmployeeResponse>(
      `${this.businessUrl(businessId)}/employees/${employeeId}`,
      request,
    );
  }

  /** DELETE /api/businesses/{businessId}/employees/{employeeId} */
  deleteEmployee(businessId: number, employeeId: number): Observable<void> {
    return this.http.delete<void>(`${this.businessUrl(businessId)}/employees/${employeeId}`);
  }

  /** PUT /api/businesses/{businessId}/employees/{employeeId}/services */
  updateEmployeeServices(
    businessId: number,
    employeeId: number,
    serviceIds: number[],
  ): Observable<ManagedEmployeeResponse> {
    return this.http.put<ManagedEmployeeResponse>(
      `${this.businessUrl(businessId)}/employees/${employeeId}/services`,
      { serviceIds } satisfies UpdateEmployeeServicesRequest,
    );
  }
}
