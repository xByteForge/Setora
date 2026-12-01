import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { BusinessDetail } from '../../../core/ui-models/business-detail.model';

@Component({
  selector: 'app-business-info',
  standalone: true,
  imports: [TranslocoModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="card">
      <h2>{{ 'BUSINESS_DETAIL.CONTACT' | transloco }}</h2>
      <dl>
        <dt>{{ 'BUSINESS_DETAIL.EMAIL' | transloco }}</dt>
        <dd>{{ business().email }}</dd>
        <dt>{{ 'BUSINESS_DETAIL.PHONE' | transloco }}</dt>
        <dd>{{ business().phone }}</dd>
      </dl>
      <!-- TODO: program de lucru, când backend-ul trimite openingHours -->
    </section>

    <section class="card">
      <h2>{{ 'BUSINESS_DETAIL.LOCATION' | transloco }}</h2>
      <p class="address">{{ business().location.address }}</p>
      <!-- Harta: placeholder, se implementează separat -->
      <div class="map-placeholder" aria-hidden="true"></div>
    </section>
  `,
  styles: [`
    .card { display: flex; flex-direction: column; gap: 12px; padding: 20px; margin-bottom: 16px; border: 1px solid var(--border-color); border-radius: 12px; background: var(--paper); }
    h2 { margin: 0; font-size: 18px; }
    dl { margin: 0; display: grid; gap: 4px; }
    dt { font-size: 13px; color: var(--text-secondary); margin-top: 8px; }
    dd { margin: 0; font-weight: 700; }
    .address { margin: 0; color: var(--text-secondary); }
    .map-placeholder { height: 200px; border-radius: 12px; background: var(--mint-wash); }
  `],
})
export class BusinessInfoComponent {
  readonly business = input.required<BusinessDetail>();
}