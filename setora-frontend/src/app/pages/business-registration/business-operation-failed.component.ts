import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { map } from 'rxjs';
import {
  BusinessOperationMode,
  BusinessRegistrationStatusComponent,
  RegisteredBusinessSummary,
} from './business-registration-status/business-registration-status.component';

interface FailedNavigationState {
  business?: RegisteredBusinessSummary;
  businessId?: string | number;
}

@Component({
  selector: 'app-business-operation-failed',
  standalone: true,
  imports: [BusinessRegistrationStatusComponent],
  template: `
    <app-business-registration-status
      status="failed"
      [mode]="mode()"
      [business]="business()"
      [retryRoute]="retryRoute()"
      backRoute="/my-businesses"
    />
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessOperationFailedComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  private readonly navState = this.router.currentNavigation()?.extras.state as
    FailedNavigationState | undefined;

  readonly mode = toSignal(
    this.route.data.pipe(map((d) => (d['operationMode'] as BusinessOperationMode) ?? 'register')),
    { initialValue: 'register' as BusinessOperationMode },
  );

  private readonly queryBusinessId = toSignal(
    this.route.queryParamMap.pipe(map((p) => p.get('businessId'))),
    { initialValue: null },
  );

  readonly business = computed<RegisteredBusinessSummary | null>(
    () => this.navState?.business ?? null,
  );

  readonly retryRoute = computed(() => {
    if (this.mode() === 'register') {
      return '/register-business';
    }
    const id = this.navState?.businessId ?? this.queryBusinessId();
    return id ? `/edit-business-details/${id}` : '/my-businesses';
  });
}
