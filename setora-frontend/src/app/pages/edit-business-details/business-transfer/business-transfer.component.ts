import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideChevronRight, LucideUserX } from '@lucide/angular';
import { finalize } from 'rxjs';
import { ApiError } from '../../../core/api/api-error.interceptor';
import { BusinessTransferApi } from '../../../core/api/business-transfers.api';
import { BusinessTransfer, errorCodeOf } from '../../../core/ui-models/business-transfers.model';

type TransferView = 'loading' | 'form' | 'pending' | 'notFound';

@Component({
  selector: 'app-business-transfer',
  standalone: true,
  imports: [TranslocoModule, ReactiveFormsModule, DatePipe, LucideChevronRight, LucideUserX],
  templateUrl: './business-transfer.component.html',
  styleUrls: ['../business-management-shared.css', './business-transfer.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessTransferComponent {
  private readonly api = inject(BusinessTransferApi);
  private readonly fb = inject(FormBuilder);
  private readonly destroyRef = inject(DestroyRef);

  readonly businessId = input.required<number>();
  readonly businessName = input<string>('');

  readonly view = signal<TransferView>('loading');
  readonly pending = signal<BusinessTransfer | null>(null);
  readonly failed = signal(false);
  readonly sending = signal(false);
  readonly errorKey = signal<string | null>(null);
  readonly notFoundEmail = signal('');

  readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
  });

  constructor() {
    effect(() => {
      const id = this.businessId();
      untracked(() => this.loadPending(id));
    });
  }

  send(): void {
    this.form.markAllAsTouched();
    this.errorKey.set(null);
    if (this.form.invalid || this.sending()) return;

    const email = this.form.getRawValue().email.trim();
    this.sending.set(true);

    this.api
      .create(this.businessId(), email)
      .pipe(
        finalize(() => this.sending.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (transfer) => {
          this.form.reset();
          this.showPending(transfer);
        },
        error: (error: unknown) => this.onSendError(error, email),
      });
  }

  cancel(): void {
    const transfer = this.pending();
    if (!transfer || this.sending()) return;

    this.errorKey.set(null);
    this.sending.set(true);

    this.api
      .cancel(transfer.id)
      .pipe(
        finalize(() => this.sending.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          this.pending.set(null);
          this.view.set('form');
        },
        error: (error: unknown) => {
          // cererea a primit deja un răspuns: reîncărcăm starea reală
          this.errorKey.set(
            errorCodeOf(error instanceof ApiError ? error.body : null) === 'INVALID_STATE'
              ? 'EDIT_BUSINESS.TRANSFER.ERROR_ALREADY_ANSWERED'
              : 'EDIT_BUSINESS.TRANSFER.ERROR_GENERIC',
          );
          this.loadPending(this.businessId(), true);
        },
      });
  }

  tryAnotherEmail(): void {
    this.errorKey.set(null);
    this.view.set('form');
  }

  private onSendError(error: unknown, email: string): void {
    if (!(error instanceof ApiError)) {
      this.errorKey.set('EDIT_BUSINESS.TRANSFER.ERROR_GENERIC');
      return;
    }

    const code = errorCodeOf(error.body);
    if (error.status === 404) {
      this.notFoundEmail.set(email);
      this.view.set('notFound');
    } else if (code === 'INVALID_INPUT') {
      this.errorKey.set('EDIT_BUSINESS.TRANSFER.ERROR_OWN_EMAIL');
    } else if (code === 'VALIDATION_ERROR') {
      this.errorKey.set('EDIT_BUSINESS.TRANSFER.ERROR_EMAIL');
    } else if (code === 'DATA_CONFLICT') {
      this.errorKey.set('EDIT_BUSINESS.TRANSFER.ERROR_PENDING_EXISTS');
      this.loadPending(this.businessId(), true);
    } else if (error.status === 403) {
      this.errorKey.set('EDIT_BUSINESS.TRANSFER.ERROR_FORBIDDEN');
    } else {
      this.errorKey.set('EDIT_BUSINESS.TRANSFER.ERROR_GENERIC');
    }
  }

  private loadPending(businessId: number, keepError = false): void {
    if (!Number.isInteger(businessId) || businessId <= 0) return;

    this.view.set('loading');
    this.failed.set(false);
    if (!keepError) this.errorKey.set(null);

    this.api
      .getPendingForBusiness(businessId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (transfer) => {
          if (transfer) {
            this.showPending(transfer);
          } else {
            this.pending.set(null);
            this.view.set('form');
          }
        },
        error: () => {
          this.failed.set(true);
          this.pending.set(null);
          this.view.set('form');
        },
      });
  }

  private showPending(transfer: BusinessTransfer): void {
    this.pending.set(transfer);
    this.view.set('pending');
  }
}
