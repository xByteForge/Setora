import { ChangeDetectionStrategy, Component, computed, input, output, signal } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { ServiceOffer } from '../../../core/ui-models/business-detail-view.model';


@Component({
  selector: 'app-business-services',
  standalone: true,
  imports: [TranslocoModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="section">
      <h2>{{ 'BUSINESS_DETAIL.SERVICES' | transloco }}</h2>

      <input
        class="search"
        type="search"
        [placeholder]="'BUSINESS_DETAIL.SEARCH_SERVICE' | transloco"
        (input)="query.set($any($event.target).value)"
      />

      @if (filtered().length === 0) {
        <p class="empty">{{ 'BUSINESS_DETAIL.NO_SERVICES' | transloco }}</p>
      }

      <ul class="list">
        @for (s of filtered(); track s.id) {
          <li class="card">
            <div>
              <h3>{{ s.name }}</h3>
              <p class="desc">{{ s.description }}</p>
              <p class="meta">{{ 'BUSINESS_DETAIL.DURATION' | transloco: { minutes: s.durationMinutes } }}</p>
            </div>
            <div class="right">
              <strong>{{ 'BUSINESS_DETAIL.PRICE' | transloco: { price: s.price } }}</strong>
              <button type="button" class="choose" (click)="choose.emit(s)">
                {{ 'BUSINESS_DETAIL.CHOOSE' | transloco }}
              </button>
            </div>
          </li>
        }
      </ul>
    </section>
  `,
  styles: [`
    .section { display: flex; flex-direction: column; gap: 16px; }
    h2 { margin: 0; font-size: 24px; }
    .search { height: 44px; padding: 0 12px; border: 1px solid var(--control-border); border-radius: 8px; background: var(--paper); color: var(--ink); font: inherit; }
    .list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 12px; }
    .card { display: flex; justify-content: space-between; gap: 16px; padding: 16px; border: 1px solid var(--border-color); border-radius: 12px; background: var(--paper); }
    h3 { margin: 0; font-size: 16px; }
    .desc { margin: 4px 0; color: var(--text-secondary); font-size: 14px; }
    .meta { margin: 0; color: var(--text-secondary); font-size: 13px; }
    .right { display: flex; flex-direction: column; align-items: flex-end; gap: 8px; }
    .choose { height: 36px; padding: 0 16px; border: 0; border-radius: 8px; background: var(--brand-mint); color: #052e27; font-weight: 700; cursor: pointer; }
    .empty { color: var(--text-secondary); }
  `],
})
export class BusinessServicesComponent {
  readonly services = input<ServiceOffer[]>([]);
  readonly choose = output<ServiceOffer>();
  readonly query = signal('');

  readonly filtered = computed(() => {
    const q = this.query().trim().toLowerCase();
    return q ? this.services().filter((s) => s.name.toLowerCase().includes(q)) : this.services();
  });
}