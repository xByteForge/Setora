import { DatePipe, LowerCasePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideArrowRightLeft } from '@lucide/angular';
import { distinctUntilChanged, finalize, map, Observable } from 'rxjs';
import { ApiError } from '../../core/api/api-error.interceptor';
import { BusinessTransferApi } from '../../core/api/business-transfers.api';
import { BusinessService } from '../../core/services/business.service';
import { UserService } from '../../core/services/user.service';
import { BusinessTransfer, errorCodeOf } from '../../core/ui-models/business-transfers.model';

type TransferAction = 'accept' | 'decline' | 'cancel';

@Component({
  selector: 'app-business-transfers',
  standalone: true,
  imports: [TranslocoModule, DatePipe, LowerCasePipe, RouterLink, LucideArrowRightLeft],
  templateUrl: './business-transfers.component.html',
  styleUrl: './business-transfers.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessTransfersComponent {
  private readonly api = inject(BusinessTransferApi);
  private readonly route = inject(ActivatedRoute);
  private readonly users = inject(UserService);
  private readonly businesses = inject(BusinessService);
  private readonly destroyRef = inject(DestroyRef);

  readonly transfer = signal<BusinessTransfer | null>(null);
  readonly loading = signal(true);
  readonly loadErrorKey = signal<string | null>(null);
  readonly updating = signal<TransferAction | null>(null);
  readonly actionErrorKey = signal<string | null>(null);
  readonly doneKey = signal<string | null>(null);

  readonly isReceiver = computed(
    () => this.transfer()?.toUserId === this.users.currentUser()?.id,
  );
  readonly isSender = computed(
    () => this.transfer()?.fromUserId === this.users.currentUser()?.id,
  );
  readonly isPending = computed(() => this.transfer()?.status === 'PENDING');

  private transferId = NaN;

  constructor() {
    this.route.paramMap
      .pipe(
        map((p) => Number(p.get('id'))),
        distinctUntilChanged(),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((id) => {
        this.transferId = id;
        this.doneKey.set(null);
        this.actionErrorKey.set(null);
        this.load();
      });
  }

  accept(): void {
    this.run('accept', this.api.accept(this.transferId), 'BUSINESS_TRANSFERS.DONE_ACCEPTED');
  }

  decline(): void {
    this.run('decline', this.api.decline(this.transferId), 'BUSINESS_TRANSFERS.DONE_DECLINED');
  }

  cancel(): void {
    this.run('cancel', this.api.cancel(this.transferId), 'BUSINESS_TRANSFERS.DONE_CANCELLED');
  }

  private run(action: TransferAction, request$: Observable<BusinessTransfer>, doneKey: string): void {
    if (this.updating() !== null) return;

    this.updating.set(action);
    this.actionErrorKey.set(null);

    request$
      .pipe(
        finalize(() => this.updating.set(null)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (updated) => {
          this.transfer.set(updated);
          this.doneKey.set(doneKey);
          // noul proprietar devine ADMIN: reîncărcăm profilul (rolul) și businessurile deținute
          if (action === 'accept') {
            this.users.loadCurrentUser().subscribe();
            this.businesses.refreshOwned();
          }
        },
        error: (error: unknown) => {
          const code = errorCodeOf(error instanceof ApiError ? error.body : null);
          if (code === 'INVALID_STATE') {
            this.actionErrorKey.set('BUSINESS_TRANSFERS.ERROR_ALREADY_ANSWERED');
            this.load();
          } else {
            this.actionErrorKey.set('BUSINESS_TRANSFERS.ERROR_ACTION');
          }
        },
      });
  }

  private load(): void {
    if (!Number.isInteger(this.transferId) || this.transferId <= 0) {
      this.transfer.set(null);
      this.loading.set(false);
      this.loadErrorKey.set('BUSINESS_TRANSFERS.ERROR_NOT_FOUND');
      return;
    }

    this.loading.set(this.transfer() === null);
    this.loadErrorKey.set(null);

    this.api
      .getById(this.transferId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (transfer) => {
          this.transfer.set(transfer);
          this.loading.set(false);
        },
        error: (error: unknown) => {
          const status = error instanceof ApiError ? error.status : 0;
          this.transfer.set(null);
          this.loadErrorKey.set(
            status === 404
              ? 'BUSINESS_TRANSFERS.ERROR_NOT_FOUND'
              : status === 403
                ? 'BUSINESS_TRANSFERS.ERROR_FORBIDDEN'
                : 'BUSINESS_TRANSFERS.ERROR',
          );
          this.loading.set(false);
        },
      });
  }
}
