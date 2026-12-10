import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, map, of } from 'rxjs';
import { Appointment } from '../models/appointment.model';
import { Employee } from '../models/employee.model';
import { CreateAppointmentPayload } from '../ui-models/create-appointment-payload.model';
import { AppointmentSummary } from '../ui-models/appointment-summary.model';
import { addMinutes, BUSINESS_TIMEZONE, businessLocalToInstant, todayIn } from '../utils/date.util';
import { API_BASE_URL } from '../api/api.config';
import { CatalogService } from './catalog.service';
import { PaymentMethod } from '../models/enums/payment-method.model';
import { AppointmentStatus } from '../models/enums/appointment-status.model';

const WORK_START = 9 * 60; // 09:00
const WORK_END = 18 * 60; // 18:00
const SLOT_STEP = 30; // din 30 în 30 de minute

const toHHmm = (min: number): string =>
  `${String(Math.floor(min / 60)).padStart(2, '0')}:${String(min % 60).padStart(2, '0')}`;

const INITIAL_EMPLOYEES: Employee[] = [
  {
    id: 1,
    businessId: 87,
    userId: 1,
    active: true,
    serviceIds: [1, 2],
    name: 'Ioana Radu',
    employmentRole: 'Specialist',
  },
  {
    id: 2,
    businessId: 87,
    userId: 2,
    active: true,
    serviceIds: [2, 3],
    name: 'Mihai Marin',
    employmentRole: 'Specialist',
  },
  {
    id: 3,
    businessId: 87,
    userId: 3,
    active: true,
    serviceIds: [1, 3, 4],
    name: 'Ana Dobre',
    employmentRole: 'Specialist',
  },
  {
    id: 4,
    businessId: 87,
    userId: 4,
    active: true,
    serviceIds: [2, 4],
    name: 'David Munteanu',
    employmentRole: 'Specialist',
  },
];

const TODAY = todayIn(BUSINESS_TIMEZONE);

/** Programări mock CONFIRMED pe ziua curentă, pentru verificarea vizuală (ex. dark mode). */
const INITIAL_APPOINTMENTS: Appointment[] = [
  {
    id: -1,
    clientId: null,
    clientName: 'Andrei Pavel',
    clientPhone: '0721 111 222',
    clientEmail: 'andrei.pavel@exemplu.ro',
    clientNote: null,
    employeeId: 1,
    employeeName: 'Ioana Radu',
    serviceId: 1,
    serviceName: 'Tuns & coafat',
    start: businessLocalToInstant(TODAY, '09:30', BUSINESS_TIMEZONE),
    end: businessLocalToInstant(TODAY, '10:30', BUSINESS_TIMEZONE),
    status: 'CONFIRMED',
    priceAtAppointment: 150,
    paymentMethod: 'PHYSICAL',
    createdAt: new Date().toISOString(),
  },
  {
    id: -2,
    clientId: null,
    clientName: 'Irina Popescu',
    clientPhone: '0722 333 444',
    clientEmail: 'irina.popescu@exemplu.ro',
    clientNote: null,
    employeeId: 2,
    employeeName: 'Mihai Marin',
    serviceId: 3,
    serviceName: 'Tuns & barbă',
    start: businessLocalToInstant(TODAY, '11:00', BUSINESS_TIMEZONE),
    end: businessLocalToInstant(TODAY, '12:00', BUSINESS_TIMEZONE),
    status: 'CONFIRMED',
    priceAtAppointment: 120,
    paymentMethod: 'PHYSICAL',
    createdAt: new Date().toISOString(),
  },
  {
    id: -3,
    clientId: null,
    clientName: 'Elena Dumitrescu',
    clientPhone: '0723 555 666',
    clientEmail: 'elena.d@exemplu.ro',
    clientNote: null,
    employeeId: 3,
    employeeName: 'Ana Dobre',
    serviceId: 4,
    serviceName: 'Manichiură',
    start: businessLocalToInstant(TODAY, '14:00', BUSINESS_TIMEZONE),
    end: businessLocalToInstant(TODAY, '15:00', BUSINESS_TIMEZONE),
    status: 'CONFIRMED',
    priceAtAppointment: 100,
    paymentMethod: 'PHYSICAL',
    createdAt: new Date().toISOString(),
  },
];

export interface BackendAppointmentDto {
  id: number;
  businessId: number;
  serviceId: number;
  serviceName: string;
  durationMinutes: number;
  clientId: number;
  clientName: string;
  clientPhone: string | null;
  clientEmail: string | null;
  employeeId: number;
  employeeName: string;
  date: string;
  startTime: string;
  endTime: string;
  status: AppointmentStatus;
  price: number;
  paymentMethod: PaymentMethod;
  clientNote: string | null;
}

export interface BackendSummaryDto {
  number: number;
  confirmed: number;
  pending?: number;
  cancelled: number;
}

@Injectable({ providedIn: 'root' })
export class CalendarService {
  private readonly http = inject(HttpClient);
  private readonly catalog = inject(CatalogService);
  private readonly apiUrl = `${inject(API_BASE_URL)}/appointments`;

  private readonly appointmentsSignal = signal<Appointment[]>(INITIAL_APPOINTMENTS);
  private readonly employeesSignal = signal<Employee[]>(INITIAL_EMPLOYEES);

  constructor() {
    this.loadAppointments();
  }

  /** Încarcă programările din backend pentru business-ul dat */
  loadAppointments(businessId = this.catalog.getBusiness().id): void {
    const params = new HttpParams().set('businessId', businessId);
    const tz = this.timezone();

    this.http.get<BackendAppointmentDto[]>(this.apiUrl, { params }).subscribe({
      next: (data) => {
        const mapped: Appointment[] = data.map((item) => {
          const dateStr = item.date;
          const startTimeStr =
            item.startTime?.length >= 5 ? item.startTime.substring(0, 5) : '00:00';
          const endTimeStr = item.endTime?.length >= 5 ? item.endTime.substring(0, 5) : '00:00';

          const start = businessLocalToInstant(dateStr, startTimeStr, tz);
          const end = businessLocalToInstant(dateStr, endTimeStr, tz);

          return {
            id: item.id,
            clientId: item.clientId ?? null,
            clientName: item.clientName ?? '',
            clientPhone: item.clientPhone ?? null,
            clientEmail: item.clientEmail ?? null,
            clientNote: item.clientNote ?? null,
            employeeId: item.employeeId,
            employeeName: item.employeeName ?? '',
            serviceId: item.serviceId,
            serviceName: item.serviceName ?? '',
            start,
            end,
            status: item.status,
            priceAtAppointment: Number(item.price ?? 0),
            paymentMethod: item.paymentMethod ?? 'PHYSICAL',
            createdAt: new Date().toISOString(),
          };
        });

        this.appointmentsSignal.set([...INITIAL_APPOINTMENTS, ...mapped]);

        // Extragem dinamic angajații unici din programări și îi îmbinăm cu lista inițială
        const employeeMap = new Map<number, Employee>();
        INITIAL_EMPLOYEES.forEach((emp) =>
          employeeMap.set(emp.id, { ...emp, serviceIds: [...emp.serviceIds] }),
        );

        data.forEach((item) => {
          if (item.employeeId && item.employeeName) {
            const existing = employeeMap.get(item.employeeId);
            if (existing) {
              if (item.serviceId && !existing.serviceIds.includes(item.serviceId)) {
                existing.serviceIds.push(item.serviceId);
              }
            } else {
              employeeMap.set(item.employeeId, {
                id: item.employeeId,
                businessId: item.businessId || businessId,
                userId: item.employeeId,
                active: true,
                serviceIds: item.serviceId ? [item.serviceId] : [],
                name: item.employeeName,
                employmentRole: 'Specialist',
              });
            }
          }
        });

        this.employeesSignal.set(Array.from(employeeMap.values()));
      },
      error: (err) => console.error('Eroare la încărcarea programărilor:', err),
    });
  }

  getAppointments(): Appointment[] {
    return this.appointmentsSignal();
  }

  getEmployees(): Employee[] {
    return this.employeesSignal();
  }

  /** Obține sumarul zilnic corespunzător rutei GET /api/appointments/summary */
  getSummary(businessId: number, date: string): Observable<AppointmentSummary> {
    const params = new HttpParams().set('businessId', businessId).set('date', date);

    return this.http.get<BackendSummaryDto>(`${this.apiUrl}/summary`, { params }).pipe(
      map((res) => ({
        total: res.number ?? 0,
        confirmed: res.confirmed ?? 0,
        cancelled: res.cancelled ?? 0,
      })),
    );
  }

  /** Calculează sloturile libere pe baza programărilor existente */
  getAvailableSlots(employeeId: number | null, date: string, durationMinutes: number): string[] {
    const slots: string[] = [];
    const currentAppointments = this.appointmentsSignal();
    const tz = this.timezone();

    const dayAppointments = currentAppointments.filter((app) => {
      if (!app.start) return false;
      const matchesEmployee = employeeId === null || app.employeeId === employeeId;
      return matchesEmployee && app.status !== 'CANCELLED';
    });

    const nowMs = Date.now();

    for (let m = WORK_START; m + durationMinutes <= WORK_END; m += SLOT_STEP) {
      const time = toHHmm(m);
      const slotStart = businessLocalToInstant(date, time, tz);
      const slotEnd = addMinutes(slotStart, durationMinutes);
      const startMs = Date.parse(slotStart);
      const endMs = Date.parse(slotEnd);

      if (startMs <= nowMs) {
        continue;
      }

      const isOverlap = dayAppointments.some((app) => {
        const aStartMs = Date.parse(app.start);
        const aEndMs = Date.parse(app.end);
        return startMs < aEndMs && endMs > aStartMs;
      });

      if (!isOverlap) {
        slots.push(time);
      }
    }

    return slots;
  }

  /** Creează o programare prin POST /api/appointments/ghost */
  create(payload: CreateAppointmentPayload): Observable<Appointment> {
    const matchingEmployee = this.employeesSignal().find((e) =>
      e.serviceIds.includes(payload.serviceId),
    );
    const chosenEmployeeId = payload.employeeId
      ? Number(payload.employeeId)
      : (matchingEmployee?.id ?? 1);
    const timeStr = payload.startTime?.length === 5 ? `${payload.startTime}:00` : payload.startTime;

    const backendPayload = {
      businessId: this.catalog.getBusiness().id,
      serviceId: payload.serviceId,
      employeeId: chosenEmployeeId,
      clientName: payload.clientName,
      clientPhone: payload.clientPhone,
      clientEmail: payload.clientEmail?.trim() || 'client1@setora.test',
      date: payload.date,
      startTime: timeStr,
      paymentMethod: 'PHYSICAL',
      clientNote: payload.clientNote || null,
    };

    const tz = this.timezone();

    return this.http.post<BackendAppointmentDto>(`${this.apiUrl}/ghost`, backendPayload).pipe(
      map((created) => {
        const dateStr = created.date || payload.date;
        const sTime =
          created.startTime?.length >= 5 ? created.startTime.substring(0, 5) : payload.startTime;
        const eTime = created.endTime?.length >= 5 ? created.endTime.substring(0, 5) : sTime;

        const normalized: Appointment = {
          id: created.id,
          clientId: created.clientId ?? null,
          clientName: created.clientName ?? payload.clientName,
          clientPhone: created.clientPhone ?? payload.clientPhone,
          clientEmail: created.clientEmail ?? payload.clientEmail,
          clientNote: created.clientNote ?? payload.clientNote ?? null,
          employeeId: created.employeeId ?? chosenEmployeeId,
          employeeName: created.employeeName ?? '',
          serviceId: created.serviceId ?? payload.serviceId,
          serviceName: created.serviceName ?? '',
          start: businessLocalToInstant(dateStr, sTime, tz),
          end: businessLocalToInstant(dateStr, eTime, tz),
          status: created.status ?? 'CONFIRMED',
          priceAtAppointment: Number(created.price ?? 0),
          paymentMethod: created.paymentMethod ?? 'PHYSICAL',
          createdAt: new Date().toISOString(),
        };

        this.appointmentsSignal.update((list) => [...list, normalized]);
        return normalized;
      }),
    );
  }

  /** Anulează o programare prin PATCH /api/appointments/{id}/cancel */
  cancel(id: number): Observable<Appointment> {
    if (id < 0) {
      const current = this.appointmentsSignal().find((a) => a.id === id);
      if (current) {
        const updated: Appointment = { ...current, status: 'CANCELLED' };
        this.appointmentsSignal.update((list) => list.map((a) => (a.id === id ? updated : a)));
        return of(updated);
      }
    }

    const tz = this.timezone();

    return this.http.patch<BackendAppointmentDto>(`${this.apiUrl}/${id}/cancel`, {}).pipe(
      map((cancelled) => {
        const current = this.appointmentsSignal().find((a) => a.id === id);
        const dateStr = cancelled.date || todayIn(tz);
        const sTime =
          cancelled.startTime?.length >= 5 ? cancelled.startTime.substring(0, 5) : '00:00';
        const eTime = cancelled.endTime?.length >= 5 ? cancelled.endTime.substring(0, 5) : '00:00';

        const normalized: Appointment = {
          id: cancelled.id,
          clientId: cancelled.clientId ?? current?.clientId ?? null,
          clientName: cancelled.clientName ?? current?.clientName ?? '',
          clientPhone: cancelled.clientPhone ?? current?.clientPhone ?? null,
          clientEmail: cancelled.clientEmail ?? current?.clientEmail ?? null,
          clientNote: cancelled.clientNote ?? current?.clientNote ?? null,
          employeeId: cancelled.employeeId ?? current?.employeeId ?? 1,
          employeeName: cancelled.employeeName ?? current?.employeeName ?? '',
          serviceId: cancelled.serviceId ?? current?.serviceId ?? 1,
          serviceName: cancelled.serviceName ?? current?.serviceName ?? '',
          start: businessLocalToInstant(dateStr, sTime, tz),
          end: businessLocalToInstant(dateStr, eTime, tz),
          status: cancelled.status ?? 'CANCELLED',
          priceAtAppointment: Number(cancelled.price ?? current?.priceAtAppointment ?? 0),
          paymentMethod: cancelled.paymentMethod ?? current?.paymentMethod ?? 'PHYSICAL',
          createdAt: current?.createdAt || new Date().toISOString(),
        };

        this.appointmentsSignal.update((list) => list.map((a) => (a.id === id ? normalized : a)));
        return normalized;
      }),
    );
  }

  private timezone(): string {
    return this.catalog.getBusiness().timezone;
  }
}
