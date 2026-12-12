import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideTransloco, TranslocoLoader } from '@ngneat/transloco';
import { of } from 'rxjs';
import { Employee } from '../../../core/models/employee.model';
import { AppointmentFilters } from '../../../core/ui-models/appointment-filters.model';
import { CalendarAppointment } from '../../../core/ui-models/calendar-appointment.model';
import { businessLocalToInstant } from '../../../core/utils/date.util';
import { filterAppointments } from '../appointment-filters/appointment-filters.util';
import { AppointmentCalendarComponent } from './appointment-calendar.component';

class StubTranslocoLoader implements TranslocoLoader {
  getTranslation() {
    return of({});
  }
}

const TZ = 'Europe/Bucharest';

const EMPLOYEES: Employee[] = [
  {
    id: 1,
    businessId: 1,
    userId: 1,
    active: true,
    serviceIds: [1],
    name: 'Ana Ionescu',
    employmentRole: 'Coafură',
  },
];

const makeAppt = (id: number, startTime: string, endTime: string): CalendarAppointment => ({
  id,
  employeeId: 1,
  serviceId: 1,
  clientName: `Client ${id}`,
  serviceName: 'Tuns',
  start: businessLocalToInstant('2026-11-07', startTime, TZ),
  end: businessLocalToInstant('2026-11-07', endTime, TZ),
  status: 'CONFIRMED',
});

describe('AppointmentCalendarComponent', () => {
  let fixture: ComponentFixture<AppointmentCalendarComponent>;
  let component: AppointmentCalendarComponent;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AppointmentCalendarComponent],
      providers: [
        provideTransloco({
          config: { availableLangs: ['en'], defaultLang: 'en' },
          loader: StubTranslocoLoader,
        }),
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(AppointmentCalendarComponent);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('employees', EMPLOYEES);
    fixture.componentRef.setInput('appointments', []);
    fixture.componentRef.setInput('timezone', TZ);
    component.selectedDate.set(new Date(2026, 10, 7));
  });

  it('keeps minimum 8-hour grid height for a small 09:00–10:00 interval', () => {
    fixture.componentRef.setInput('timeRange', { from: 9 * 60, to: 10 * 60 });
    fixture.detectChanges();

    expect(component.startHour()).toBe(9);
    expect(component.endHour()).toBe(17);
    expect(component.hours()).toEqual([9, 10, 11, 12, 13, 14, 15, 16]);
    expect(component.gridHeight()).toBe(480);
    expect(component.beforeRangeHeight()).toBe(0);
    expect(component.afterRangeTop()).toBe(60);
    expect(component.hasAfterRange()).toBe(true);
    expect(component.isHourOutsideRange(9)).toBe(false);
    expect(component.isHourOutsideRange(10)).toBe(true);
  });

  it('shades outside 09:30–10:30 while only rendering appointments in that interval', () => {
    const timeRange = { from: 9 * 60 + 30, to: 10 * 60 + 30 };
    const filters: AppointmentFilters = { employeeId: null, status: null, timeRange };
    const all = [
      makeAppt(1, '08:30', '09:30'),
      makeAppt(2, '09:30', '10:30'),
      makeAppt(3, '10:30', '11:30'),
      makeAppt(4, '14:00', '15:00'),
    ];
    const filtered = filterAppointments(all, filters, TZ);

    fixture.componentRef.setInput('timeRange', timeRange);
    fixture.componentRef.setInput('appointments', filtered);
    fixture.detectChanges();

    expect(component.startHour()).toBe(9);
    expect(component.endHour()).toBe(17);
    expect(component.gridHeight()).toBe(480);
    expect(component.beforeRangeHeight()).toBe(30);
    expect(component.afterRangeTop()).toBe(90);
    expect(component.hasAfterRange()).toBe(true);
    expect(component.isHourOutsideRange(9)).toBe(false);
    expect(component.isHourOutsideRange(10)).toBe(false);
    expect(component.isHourOutsideRange(11)).toBe(true);

    const renderedIds = component.columns()[0].appointments.map((p) => p.appointment.id);
    expect(renderedIds).toEqual([2]);
  });

  it('clamps end-of-day narrow interval 22:00–23:00 to 16:00–24:00', () => {
    fixture.componentRef.setInput('timeRange', { from: 22 * 60, to: 23 * 60 });
    fixture.detectChanges();

    expect(component.startHour()).toBe(16);
    expect(component.endHour()).toBe(24);
    expect(component.gridHeight()).toBe(480);
    expect(component.beforeRangeHeight()).toBe(360);
    expect(component.afterRangeTop()).toBe(420);
    expect(component.hasAfterRange()).toBe(true);
  });

  it('has no out-of-range shading for default 09:00–17:00 or full-day 00:00–24:00', () => {
    fixture.componentRef.setInput('timeRange', { from: 9 * 60, to: 17 * 60 });
    fixture.detectChanges();
    expect(component.gridHeight()).toBe(480);
    expect(component.beforeRangeHeight()).toBe(0);
    expect(component.hasAfterRange()).toBe(false);

    fixture.componentRef.setInput('timeRange', { from: 0, to: 24 * 60 });
    fixture.detectChanges();
    expect(component.gridHeight()).toBe(1440);
    expect(component.beforeRangeHeight()).toBe(0);
    expect(component.hasAfterRange()).toBe(false);
  });
});
