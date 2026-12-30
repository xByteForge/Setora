import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslocoModule } from '@ngneat/transloco';

export type RegistrationStatus = 'pending' | 'success' | 'failed';
export type BusinessOperationMode = 'register' | 'edit';

export interface RegisteredBusinessSummary {
  id?: number | null;
  name: string;
  slug: string;
  address: string; // ex: "Bd. Dacia 34, Bucuresti, Romania"
  coverUrl: string | null;
}

@Component({
  selector: 'app-business-registration-status',
  standalone: true,
  imports: [TranslocoModule, RouterLink],
  templateUrl: './business-registration-status.component.html',
  styleUrl: './business-registration-status.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '[class.is-embedded]': 'embedded()',
  },
})
export class BusinessRegistrationStatusComponent {
  readonly status = input.required<RegistrationStatus>();
  readonly mode = input<BusinessOperationMode>('register');
  readonly business = input<RegisteredBusinessSummary | null>(null);
  readonly retryRoute = input<string | null>(null);
  readonly backRoute = input<string>('/my-businesses');
  readonly embedded = input<boolean>(false);

  readonly backToForm = output<void>();

  // TODO: cand exista pagina publica a businessului (business/:slug), VIEW_PROFILE trebuie sa duca acolo
  readonly discoverRoute = '/discover';

  readonly profileRoute = computed(() => {
    const id = this.business()?.id;
    return id != null ? ['/business', id] : this.discoverRoute;
  });

  readonly keyPrefix = computed(() =>
    this.mode() === 'edit' ? 'EDIT_BUSINESS.STATUS.' : 'BUSINESS_REGISTRATION.STATUS.',
  );
}
