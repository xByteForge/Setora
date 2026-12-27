import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideTransloco, TranslocoLoader } from '@ngneat/transloco';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { ApiError } from '../../core/api/api-error.interceptor';
import { AuthService } from '../../core/services/auth.service';
import {
  ClientAppointment,
  ClientAppointmentsService,
  LookbackPeriod,
} from '../../core/services/client-appointments.service';
import { User } from '../../core/models/user.model';
import { NotificationService } from '../../core/services/notifcations.service';
import { SearchService } from '../../core/services/search.service';
import { ToastService } from '../../core/services/toast.service';
import { UserService } from '../../core/services/user.service';
import { NotificationItem } from '../../core/ui-models/notifications.model';
import { AppointmentsComponent } from './appointments.component';

class StubTranslocoLoader implements TranslocoLoader {
  getTranslation() {
    return of({});
  }
}

const TEST_USER: User = {
  id: 42,
  firstName: 'Andrada',
  lastName: 'Client',
  username: 'andrada',
  email: 'andrada@setora.test',
  phoneNumber: '0712345678',
  role: 'CLIENT',
};

const SAMPLE_APPOINTMENTS: ClientAppointment[] = [
  {
    id: 1,
    businessId: 10,
    business: {
      id: 10,
      name: 'Studio Armonia',
      slug: 'studio-armonia',
      categoryName: 'Beauty',
      address: 'Str. Eroilor 12',
      locationName: 'Cluj-Napoca',
      phone: '0722111222',
      email: 'contact@armonia.ro',
      thumbnailUrl: null,
      timezone: 'Europe/Bucharest',
    },
    serviceId: 100,
    serviceName: 'Haircut & Styling',
    durationMinutes: 60,
    employeeId: 5,
    employeeName: 'Ana Dobre',
    date: '2027-01-10',
    startTime: '10:00',
    endTime: '11:00',
    startIso: '2027-01-10T08:00:00Z',
    endIso: '2027-01-10T09:00:00Z',
    startMs: Date.parse('2027-01-10T08:00:00Z'),
    endMs: Date.parse('2027-01-10T09:00:00Z'),
    status: 'CONFIRMED',
    state: 'upcoming',
    price: 150,
    paymentMethod: 'PHYSICAL',
    clientNote: 'Please use sulfate-free shampoo',
    canCancel: true,
    canEditNote: true,
    canReview: false,
    reviewed: false,
  },
  {
    id: 2,
    businessId: 11,
    business: {
      id: 11,
      name: 'Forma Fitness',
      slug: 'forma-fitness',
      categoryName: 'Fitness',
      address: 'Bd. 21 Decembrie 45',
      locationName: 'Cluj-Napoca',
      phone: null,
      email: 'hi@forma.ro',
      thumbnailUrl: null,
      timezone: 'Europe/Bucharest',
    },
    serviceId: 101,
    serviceName: 'Personal Training',
    durationMinutes: 45,
    employeeId: 6,
    employeeName: 'Mihai Marin',
    date: '2026-12-10',
    startTime: '14:00',
    endTime: '14:45',
    startIso: '2026-12-10T12:00:00Z',
    endIso: '2026-12-10T12:45:00Z',
    startMs: Date.parse('2026-12-10T12:00:00Z'),
    endMs: Date.parse('2026-12-10T12:45:00Z'),
    status: 'CONFIRMED',
    state: 'completed',
    price: 220,
    paymentMethod: 'ONLINE',
    clientNote: null,
    canCancel: false,
    canEditNote: false,
    canReview: true,
    reviewed: false,
  },
  {
    id: 3,
    businessId: 10,
    business: {
      id: 10,
      name: 'Studio Armonia',
      slug: 'studio-armonia',
      categoryName: 'Beauty',
      address: 'Str. Eroilor 12',
      locationName: 'Cluj-Napoca',
      phone: '0722111222',
      email: 'contact@armonia.ro',
      thumbnailUrl: null,
      timezone: 'Europe/Bucharest',
    },
    serviceId: 102,
    serviceName: 'Manicure',
    durationMinutes: 30,
    employeeId: 5,
    employeeName: 'Ana Dobre',
    date: '2026-12-15',
    startTime: '09:00',
    endTime: '09:30',
    startIso: '2026-12-15T07:00:00Z',
    endIso: '2026-12-15T07:30:00Z',
    startMs: Date.parse('2026-12-15T07:00:00Z'),
    endMs: Date.parse('2026-12-15T07:30:00Z'),
    status: 'CANCELLED',
    state: 'cancelled',
    price: 90,
    paymentMethod: 'PHYSICAL_OR_ONLINE',
    clientNote: null,
    canCancel: false,
    canEditNote: false,
    canReview: false,
    reviewed: false,
  },
  {
    id: 4,
    businessId: 10,
    business: null,
    serviceId: 103,
    serviceName: 'Blocked Slot',
    durationMinutes: 30,
    employeeId: 5,
    employeeName: 'Ana Dobre',
    date: '2026-12-14',
    startTime: '11:00',
    endTime: '11:30',
    startIso: '2026-12-14T09:00:00Z',
    endIso: '2026-12-14T09:30:00Z',
    startMs: Date.parse('2026-12-14T09:00:00Z'),
    endMs: Date.parse('2026-12-14T09:30:00Z'),
    status: 'UNAVAILABLE',
    state: 'unavailable',
    price: 0,
    paymentMethod: null,
    clientNote: null,
    canCancel: false,
    canEditNote: false,
    canReview: false,
    reviewed: false,
  },
];

describe('AppointmentsComponent (client perspective)', () => {
  let fixture: ComponentFixture<AppointmentsComponent>;
  let component: AppointmentsComponent;

  let loadForClientMock: ReturnType<typeof vi.fn>;
  let refreshAppointmentByIdMock: ReturnType<typeof vi.fn>;
  let cancelAppointmentMock: ReturnType<typeof vi.fn>;
  let updateClientNoteMock: ReturnType<typeof vi.fn>;
  let submitReviewMock: ReturnType<typeof vi.fn>;
  let toastShowMock: ReturnType<typeof vi.fn>;
  let received$: Subject<NotificationItem>;

  beforeEach(async () => {
    loadForClientMock = vi.fn(() => of(SAMPLE_APPOINTMENTS.map((a) => ({ ...a }))));
    refreshAppointmentByIdMock = vi.fn(() =>
      of({ ...SAMPLE_APPOINTMENTS[0], status: 'CANCELLED', state: 'cancelled', canCancel: false }),
    );
    cancelAppointmentMock = vi.fn((id: number) => of({ id, status: 'CANCELLED' }));
    updateClientNoteMock = vi.fn((id: number, clientNote: string) => of({ id, clientNote }));
    submitReviewMock = vi.fn(() => of(void 0));
    toastShowMock = vi.fn();
    received$ = new Subject<NotificationItem>();

    await TestBed.configureTestingModule({
      imports: [AppointmentsComponent],
      providers: [
        provideRouter([]),
        provideTransloco({
          config: { availableLangs: ['en', 'ro'], defaultLang: 'en' },
          loader: StubTranslocoLoader,
        }),
        {
          provide: AuthService,
          useValue: {
            isAuthenticated: signal(true).asReadonly(),
          },
        },
        {
          provide: UserService,
          useValue: {
            currentUser: signal<User | null>(TEST_USER).asReadonly(),
          },
        },
        {
          provide: ClientAppointmentsService,
          useValue: {
            loadForClient: loadForClientMock,
            refreshAppointmentById: refreshAppointmentByIdMock,
            cancelAppointment: cancelAppointmentMock,
            updateClientNote: updateClientNoteMock,
            submitReview: submitReviewMock,
            clearBusinessCache: vi.fn(),
          },
        },
        {
          provide: NotificationService,
          useValue: {
            received$,
          },
        },
        {
          provide: ToastService,
          useValue: {
            show: toastShowMock,
          },
        },
        {
          provide: SearchService,
          useValue: {
            search: () => [],
          },
        },
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(AppointmentsComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('loads personal appointments and keeps UNAVAILABLE out of Cancelled count', () => {
    expect(loadForClientMock).toHaveBeenCalledWith(42, '90d' satisfies LookbackPeriod);
    expect(component.totalCount()).toBe(4);
    expect(component.upcomingCount()).toBe(1);
    expect(component.completedCount()).toBe(1);
    expect(component.cancelledCount()).toBe(1);
  });

  it('filters by tab and search query and sorts correctly', () => {
    // Smart sort puts upcoming first, then past/cancelled newest first
    expect(component.filteredAppointments().map((a) => a.id)).toEqual([1, 3, 4, 2]);

    component.setTab('cancelled');
    expect(component.filteredAppointments().map((a) => a.id)).toEqual([3]);

    component.setTab('all');
    component.searchQuery.set('Forma');
    expect(component.filteredAppointments().map((a) => a.id)).toEqual([2]);

    component.clearSearch();
    component.sortBy.set('priceDesc');
    expect(component.filteredAppointments().map((a) => a.id)).toEqual([2, 1, 3, 4]);
  });

  it('cancels an upcoming appointment and updates its card state', () => {
    const upcoming = component.appointments().find((a) => a.id === 1)!;
    component.openCancelModal(upcoming);
    component.confirmCancel();

    expect(cancelAppointmentMock).toHaveBeenCalledWith(1);
    const updated = component.appointments().find((a) => a.id === 1)!;
    expect(updated.state).toBe('cancelled');
    expect(updated.status).toBe('CANCELLED');
    expect(updated.canCancel).toBe(false);
    expect(toastShowMock).toHaveBeenCalledWith('CLIENT_APPOINTMENTS.CANCEL_MODAL.SUCCESS');
  });

  it('resyncs the card when cancel fails with conflict error (stale state)', () => {
    cancelAppointmentMock.mockReturnValueOnce(
      throwError(() => new ApiError(409, 'Appointment is already cancelled')),
    );
    const upcoming = component.appointments().find((a) => a.id === 1)!;
    component.openCancelModal(upcoming);
    component.confirmCancel();

    expect(refreshAppointmentByIdMock).toHaveBeenCalledWith(1);
    expect(component.appointments().find((a) => a.id === 1)?.state).toBe('cancelled');
  });

  it('updates client note and skips redundant PATCH when note is unchanged', () => {
    const upcoming = component.appointments().find((a) => a.id === 1)!;
    component.openNoteModal(upcoming);
    component.saveNote();
    expect(updateClientNoteMock).not.toHaveBeenCalled();

    component.openNoteModal(upcoming);
    component.noteDraft.set('Arriving 5 minutes early');
    component.saveNote();

    expect(updateClientNoteMock).toHaveBeenCalledWith(1, 'Arriving 5 minutes early');
    expect(component.appointments().find((a) => a.id === 1)?.clientNote).toBe(
      'Arriving 5 minutes early',
    );
    expect(toastShowMock).toHaveBeenCalledWith('CLIENT_APPOINTMENTS.NOTE_MODAL.SUCCESS');
  });

  it('submits a review for a completed appointment and marks it reviewed', () => {
    const completed = component.appointments().find((a) => a.id === 2)!;
    component.openReviewModal(completed);
    component.setReviewRating(5);
    component.reviewComment.set('Great trainer!');
    component.submitReview();

    expect(submitReviewMock).toHaveBeenCalledWith(11, 2, 5, 'Great trainer!');
    const updated = component.appointments().find((a) => a.id === 2)!;
    expect(updated.canReview).toBe(false);
    expect(updated.reviewed).toBe(true);
    expect(toastShowMock).toHaveBeenCalledWith('CLIENT_APPOINTMENTS.REVIEW_MODAL.SUCCESS');
  });

  it('reloads appointments automatically when a business cancellation notification arrives', () => {
    expect(loadForClientMock).toHaveBeenCalledTimes(1);

    received$.next({
      id: 99,
      kind: 'BOOKING_CANCELLED',
      title: 'Cancelled',
      body: 'Your appointment was cancelled.',
      createdAt: new Date().toISOString(),
      read: false,
    });
    fixture.detectChanges();

    expect(loadForClientMock).toHaveBeenCalledTimes(2);
  });
});
