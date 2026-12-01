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
      <p class="sub">{{ 'BUSINESS_DETAIL.SERVICES_SUBTITLE' | transloco }}</p>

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
            <div class="info">
              <h3>{{ s.name }}</h3>
              <p class="desc">{{ s.description }}</p>
              <p class="meta">
                {{ 'BUSINESS_DETAIL.DURATION' | transloco: { minutes: s.durationMinutes } }}
                @if (s.employees.length > 0) {
                  · {{ employeeNames(s) }}
                }
              </p>
            </div>

            <div class="right">
              <strong class="price">{{ 'BUSINESS_DETAIL.PRICE' | transloco: { price: s.price } }}</strong>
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
    .sub { margin: -8px 0 0; color: var(--text-secondary); }
    .search {
      height: 44px; padding: 0 12px; border: 1px solid var(--control-border); border-radius: 8px;
      background: var(--paper); color: var(--ink); font: inherit;
    }
    .search:focus-visible { outline: 2px solid var(--focus); outline-offset: 2px; }
    .list { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 12px; }
    .card {
      display: flex; justify-content: space-between; gap: 16px; padding: 16px;
      border: 1px solid var(--border-color); border-radius: 12px; background: var(--paper);
    }
    .info { min-width: 0; }
    h3 { margin: 0; font-size: 16px; }
    .desc { margin: 4px 0; color: var(--text-secondary); font-size: 14px; }
    .meta { margin: 0; color: var(--text-secondary); font-size: 13px; }
    .right { display: flex; flex-direction: column; align-items: flex-end; gap: 8px; flex-shrink: 0; }
    .price { font-size: 15px; }
    .empty { color: var(--text-secondary); }

    /* Același efect ca la „Vezi businessul” din discover */
    .choose {
      height: 36px; padding: 0 18px; border: 0; border-radius: 8px;
      background: var(--brand-mint); color: #052e27; font: inherit; font-weight: 700; cursor: pointer;
      transition: background-color 160ms cubic-bezier(0.2, 0, 0, 1), transform 120ms cubic-bezier(0.2, 0, 0, 1),
        box-shadow 160ms cubic-bezier(0.2, 0, 0, 1);
    }
    .choose:hover {
      background: var(--brand-mint-hover);
      transform: translateY(-1px);
      box-shadow: 0 6px 16px rgb(67 205 182 / 0.35);
    }
    .choose:active { transform: translateY(0) scale(0.97); box-shadow: none; }
    .choose:focus-visible { outline: 2px solid var(--focus); outline-offset: 2px; }
    @media (prefers-reduced-motion: reduce) { .choose { transition: none; } }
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

  employeeNames(s: ServiceOffer): string {
    return s.employees.map((e) => e.name).join(', ');
  }
}