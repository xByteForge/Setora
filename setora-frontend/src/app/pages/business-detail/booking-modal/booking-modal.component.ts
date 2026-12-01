import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  input,
  OnInit,
  output,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideCheck, LucideX } from '@lucide/angular';
import { finalize, of, Subject, switchMap, tap } from 'rxjs';
import { AppointmentApi } from '../../../core/api/appointment.api';
import { ModalComponent } from '../../../core/layout/modal/modal.component';
import { ServiceOffer } from '../../../core/ui-models/business-detail-view.model';


type BookingState = 'form' | 'submitting' | 'success' | 'error';

/** Data de azi în fusul local, format YYYY-MM-DD. */
function localIsoDate(d: Date): string {
  const local = new Date(d.getTime() - d.getTimezoneOffset() * 60_000);
  return local.toISOString().slice(0, 10);
}

@Component({
  selector: 'app-booking-modal',
  standalone: true,
  imports: [ReactiveFormsModule, TranslocoModule, LucideCheck, LucideX, ModalComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal
      [title]="'BUSINESS_DETAIL.BOOK_TITLE' | transloco"
      [closable]="state() !== 'submitting'"
      (closed)="closed.emit()"
    >
      @switch (state()) {
        @case ('form') {
          <p class="summary">
            <strong>{{ service().name }}</strong>
            <span>{{ 'BUSINESS_DETAIL.DURATION' | transloco: { minutes: service().durationMinutes } }}</span>
            <span>{{ 'BUSINESS_DETAIL.PRICE' | transloco: { price: service().price } }}</span>
          </p>

          @if (service().employees.length === 0) {
            <p class="error">{{ 'BUSINESS_DETAIL.NO_SPECIALIST' | transloco }}</p>
          } @else {
            <form class="form" [formGroup]="form" (ngSubmit)="submit()" novalidate>
              <label class="field">
                <span class="label">{{ 'BUSINESS_DETAIL.SPECIALIST' | transloco }}</span>
                @if (service().employees.length > 1) {
                  <select class="input" formControlName="employeeId" (change)="onScheduleChange()">
                    @for (e of service().employees; track e.id) {
                      <option [ngValue]="e.id">{{ e.name }}</option>
                    }
                  </select>
                } @else {
                  <span class="static">{{ service().employees[0].name }}</span>
                }
              </label>

              <label class="field">
                <span class="label">{{ 'BUSINESS_DETAIL.DATE' | transloco }}</span>
                <input
                  class="input"
                  type="date"
                  formControlName="date"
                  [min]="minDate"
                  (change)="onScheduleChange()"
                />
              </label>

              <label class="field">
                <span class="label">{{ 'BUSINESS_DETAIL.TIME' | transloco }}</span>
                @if (!form.controls.date.value) {
                  <span class="hint">{{ 'BUSINESS_DETAIL.SELECT_DATE' | transloco }}</span>
                } @else if (slotsLoading()) {
                  <span class="hint">{{ 'BUSINESS_DETAIL.LOADING_SLOTS' | transloco }}</span>
                } @else if (slots().length === 0) {
                  <span class="hint">{{ 'BUSINESS_DETAIL.NO_SLOTS' | transloco }}</span>
                } @else {
                  <select class="input" formControlName="time">
                    <option value="" disabled>{{ 'BUSINESS_DETAIL.PICK_TIME' | transloco }}</option>
                    @for (t of slots(); track t) {
                      <option [value]="t">{{ t }}</option>
                    }
                  </select>
                }
              </label>

              <div class="actions">
                <button type="submit" class="primary" [disabled]="!canSubmit()">
                  {{ 'BUSINESS_DETAIL.CREATE_APPOINTMENT' | transloco }}
                </button>
              </div>
            </form>
          }
        }

        @case ('submitting') {
          <div class="center" role="status">
            <span class="spinner" aria-hidden="true"></span>
            <p>{{ 'BUSINESS_DETAIL.BOOKING_LOADING' | transloco }}</p>
          </div>
        }

        @case ('success') {
          <div class="center">
            <span class="badge badge--ok" aria-hidden="true">
              <svg lucideCheck [size]="28"></svg>
            </span>
            <h3>{{ 'BUSINESS_DETAIL.BOOKING_SUCCESS_TITLE' | transloco }}</h3>
            <p>{{ 'BUSINESS_DETAIL.BOOKING_SUCCESS_TEXT' | transloco }}</p>
            <div class="actions">
              <button type="button" class="primary" (click)="closed.emit()">
                {{ 'BUSINESS_DETAIL.DONE' | transloco }}
              </button>
            </div>
          </div>
        }

        @case ('error') {
          <div class="center">
            <span class="badge badge--err" aria-hidden="true">
              <svg lucideX [size]="28"></svg>
            </span>
            <h3>{{ 'BUSINESS_DETAIL.BOOKING_ERROR_TITLE' | transloco }}</h3>
            <p>{{ 'BUSINESS_DETAIL.BOOKING_ERROR_TEXT' | transloco }}</p>
            <div class="actions">
              <button type="button" class="ghost" (click)="closed.emit()">
                {{ 'BUSINESS_DETAIL.CLOSE' | transloco }}
              </button>
              <button type="button" class="primary" (click)="retry()">
                {{ 'BUSINESS_DETAIL.TRY_AGAIN' | transloco }}
              </button>
            </div>
          </div>
        }
      }
    </app-modal>
  `,
  styles: [`
    .summary {
      display: flex; flex-wrap: wrap; gap: 4px 12px; align-items: baseline;
      margin: 0 0 16px; padding: 12px 14px; border-radius: 10px;
      background: var(--mint-wash); color: var(--accent-text); font-size: 14px;
    }
    .form { display: flex; flex-direction: column; gap: 16px; }
    .field { display: flex; flex-direction: column; gap: 6px; }
    .label { font-size: 14px; font-weight: 700; }
    .input {
      height: 44px; padding: 0 12px; border: 1px solid var(--control-border); border-radius: 8px;
      background: var(--paper); color: var(--ink); font: inherit;
    }
    .input:focus-visible { outline: 2px solid var(--focus); outline-offset: 2px; }
    .static { font-size: 15px; }
    .hint { color: var(--text-secondary); font-size: 14px; }
    .error { color: var(--status-cancelled); font-size: 14px; }
    .actions { display: flex; justify-content: flex-end; gap: 10px; margin-top: 8px; }

    .primary, .ghost {
      height: 40px; padding: 0 18px; border-radius: 8px; font: inherit; font-weight: 700; cursor: pointer;
      transition: background-color 160ms cubic-bezier(0.2, 0, 0, 1), transform 120ms cubic-bezier(0.2, 0, 0, 1),
        box-shadow 160ms cubic-bezier(0.2, 0, 0, 1);
    }
    .primary { border: 0; background: var(--brand-mint); color: #052e27; }
    .primary:hover:not(:disabled) { background: var(--brand-mint-hover); transform: translateY(-1px); box-shadow: 0 6px 16px rgb(67 205 182 / 0.35); }
    .primary:active:not(:disabled) { transform: translateY(0) scale(0.97); box-shadow: none; }
    .primary:disabled { opacity: 0.5; cursor: not-allowed; }
    .ghost { border: 1px solid var(--control-border); background: var(--paper); color: var(--ink); }
    .ghost:hover { background: var(--mint-wash); color: var(--accent-text); }
    .ghost:active { transform: scale(0.97); }
    .primary:focus-visible, .ghost:focus-visible { outline: 2px solid var(--focus); outline-offset: 2px; }

    .center { display: flex; flex-direction: column; align-items: center; gap: 12px; padding: 16px 0 8px; text-align: center; }
    .center h3 { margin: 4px 0 0; font-size: 18px; }
    .center p { margin: 0; color: var(--text-secondary); font-size: 14px; }
    .badge { width: 64px; height: 64px; display: grid; place-items: center; border-radius: 50%; }
    .badge--ok { background: var(--mint-wash); color: var(--accent-text); }
    .badge--err { background: var(--appt-cancelled-bg); color: var(--status-cancelled); }

    .spinner {
      width: 44px; height: 44px; border-radius: 50%;
      border: 4px solid var(--mint-wash); border-top-color: var(--brand-mint);
      animation: spin 800ms linear infinite;
    }
    @keyframes spin { to { transform: rotate(360deg); } }
    @media (prefers-reduced-motion: reduce) { .spinner { animation-duration: 2s; } }
  `],
})
export class BookingModalComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(AppointmentApi);
  private readonly destroyRef = inject(DestroyRef);

  readonly service = input.required<ServiceOffer>();
  readonly businessId = input.required<number>();
  readonly closed = output<void>();

  readonly minDate = localIsoDate(new Date());
  readonly state = signal<BookingState>('form');
  readonly slots = signal<string[]>([]);
  readonly slotsLoading = signal(false);

  private readonly scheduleChange$ = new Subject<void>();

  readonly form = this.fb.nonNullable.group({
    employeeId: [0, [Validators.min(1)]],
    date: ['', [Validators.required]],
    time: ['', [Validators.required]],
  });

  constructor() {
    // Când se schimbă specialistul sau ziua, reîncărcăm orele libere și golim ora aleasă.
    // switchMap anulează cererea veche, ca răspunsul vechi să nu suprascrie pe cel nou.
    this.scheduleChange$
      .pipe(
        tap(() => {
          this.form.controls.time.reset('');
          this.slots.set([]);
        }),
        switchMap(() => {
          const { employeeId, date } = this.form.getRawValue();
          if (!employeeId || !date) return of([] as string[]);

          this.slotsLoading.set(true);
          return this.api
            .getAvailableSlots(employeeId, date)
            .pipe(finalize(() => this.slotsLoading.set(false)));
        }),
        takeUntilDestroyed(),
      )
      .subscribe((slots) => this.slots.set(slots));
  }

  ngOnInit(): void {
    const employees = this.service().employees;
    if (employees.length === 1) {
      this.form.controls.employeeId.setValue(employees[0].id);
    }
  }

  onScheduleChange(): void {
    this.scheduleChange$.next();
  }

  canSubmit(): boolean {
    const { time } = this.form.getRawValue();
    return this.form.valid && time !== '' && this.slots().includes(time);
  }

  submit(): void {
    this.form.markAllAsTouched();
    if (!this.canSubmit() || this.state() === 'submitting') return;

    const v = this.form.getRawValue();
    this.state.set('submitting');

    this.api
      .createAppointment({
        businessId: this.businessId(),
        serviceId: this.service().id,
        employeeId: v.employeeId,
        startTime: `${v.date}T${v.time}:00`,
      })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => this.state.set('success'),
        error: () => this.state.set('error'),
      });
  }

  retry(): void {
    this.state.set('form');
  }
}