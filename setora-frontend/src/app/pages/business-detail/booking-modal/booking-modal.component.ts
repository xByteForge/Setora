import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  inject,
  input,
  OnInit,
  output,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideCheck, LucideX } from '@lucide/angular';
import { catchError, finalize, map, of, Subject, switchMap, tap } from 'rxjs';
import { AppointmentApi } from '../../../core/api/appointment.api';
import { ModalComponent } from '../../../core/layout/modal/modal.component';
import { ServiceOffer, TeamMember } from '../../../core/ui-models/business-detail-view.model';

type BookingState = 'form' | 'submitting' | 'success' | 'error';

/** Data de azi în fusul local, format YYYY-MM-DD. */
function localIsoDate(d = new Date()): string {
  const yyyy = d.getFullYear();
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return `${yyyy}-${mm}-${dd}`;
}

/** Ora curentă locală, format HH:mm. */
function currentLocalHhmm(d = new Date()): string {
  return `${String(d.getHours()).padStart(2, '0')}:${String(d.getMinutes()).padStart(2, '0')}`;
}

/** Adaugă minute la HH:mm. Lucrează doar cu ora afișată, deci nu are nevoie de fus. */
function addHhmm(hhmm: string, minutes: number): string {
  const total = +hhmm.slice(0, 2) * 60 + +hhmm.slice(3, 5) + minutes;
  return `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
}

function minDateValidator(getMinDate: () => string): ValidatorFn {
  return (control: AbstractControl<string>): ValidationErrors | null => {
    if (!control.value) return null;
    const min = getMinDate();
    return control.value < min ? { minDate: { min, actual: control.value } } : null;
  };
}

@Component({
  selector: 'app-booking-modal',
  standalone: true,
  imports: [ReactiveFormsModule, TranslocoModule, LucideCheck, LucideX, ModalComponent],
  templateUrl: './booking-modal.component.html',
  styleUrl: './booking-modal.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BookingModalComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(AppointmentApi);
  private readonly destroyRef = inject(DestroyRef);

  readonly service = input.required<ServiceOffer>();
  readonly businessId = input.required<number>();
  readonly employees = input.required<TeamMember[]>();
  readonly clientId = input.required<number>();
  readonly closed = output<void>();

  get minDate(): string {
    return localIsoDate();
  }

  readonly state = signal<BookingState>('form');
  readonly slots = signal<string[]>([]);
  readonly slotsLoading = signal(false);

  readonly eligibleEmployees = computed(() =>
    this.employees().filter((e) => e.serviceIds.includes(this.service().id)),
  );

  readonly form = this.fb.nonNullable.group({
    employeeId: [0, [Validators.min(1)]],
    date: ['', [Validators.required, minDateValidator(() => this.minDate)]],
    time: ['', [Validators.required]],
    clientNote: ['', [Validators.maxLength(500)]],
  });

  private readonly scheduleChange$ = new Subject<void>();

  constructor() {
    // Când se schimbă specialistul sau ziua, golim ora și reîncărcăm orele libere.
    // switchMap anulează cererea veche, ca un răspuns întârziat să nu suprascrie pe cel nou.
    this.scheduleChange$
      .pipe(
        tap(() => {
          this.form.controls.time.setValue('');
          this.slots.set([]);
        }),
        switchMap(() => this.loadSlots()),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((slots) => this.slots.set(slots));

    this.form.controls.date.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.scheduleChange$.next());

    this.form.controls.employeeId.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.scheduleChange$.next());
  }

  ngOnInit(): void {
    // Un singur specialist: îl alegem automat, ca utilizatorul să nu aibă ce alege.
    const eligible = this.eligibleEmployees();
    if (eligible.length === 1) {
      this.form.controls.employeeId.setValue(eligible[0].id, { emitEvent: false });
    }
  }

  endTime(): string {
    const start = this.form.getRawValue().time;
    return start ? addHhmm(start, this.service().durationMinutes) : '';
  }

  canSubmit(): boolean {
    const v = this.form.getRawValue();
    return (
      this.state() === 'form' &&
      this.form.valid &&
      v.employeeId > 0 &&
      v.time !== '' &&
      this.slots().includes(v.time)
    );
  }

  submit(): void {
    this.form.markAllAsTouched();
    if (!this.canSubmit()) return;

    const v = this.form.getRawValue();
    this.state.set('submitting');

    this.api
      .createAppointment({
        businessId: this.businessId(),
        serviceId: this.service().id,
        employeeId: v.employeeId,
        clientId: this.clientId(),
        date: v.date,
        startTime: v.time,
        clientNote: v.clientNote.trim() || null,
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => this.state.set('success'),
        error: () => this.state.set('error'),
      });
  }

  /** Revine la formular. Ora veche poate fi deja ocupată, deci reîncărcăm orele libere. */
  retry(): void {
    this.state.set('form');
    this.scheduleChange$.next();
  }

  private loadSlots() {
    const { date, employeeId } = this.form.getRawValue();
    const today = this.minDate;
    if (!date || employeeId < 1 || date < today) {
      return of([] as string[]);
    }

    this.slotsLoading.set(true);
    return this.api
      .getAvailableSlots(this.businessId(), date, this.service().id, employeeId)
      .pipe(
        map((rawSlots) => {
          const currentToday = this.minDate;
          if (date < currentToday) return [];

          const normalized = rawSlots.map((s) => s.slice(0, 5));
          if (date > currentToday) return normalized;

          const nowHhmm = currentLocalHhmm();
          return normalized.filter((slot) => slot >= nowHhmm);
        }),
        catchError(() => of([] as string[])),
        finalize(() => this.slotsLoading.set(false)),
      );
  }
}