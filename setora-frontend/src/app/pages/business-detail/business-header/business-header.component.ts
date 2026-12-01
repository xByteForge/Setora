import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { BusinessDetail } from '../../../core/ui-models/business-detail.model';

@Component({
  selector: 'app-business-header',
  standalone: true,
  imports: [TranslocoModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <header class="header">
      <div class="identity">
        @if (business().thumbnailUrl) {
          <img [src]="business().thumbnailUrl" [alt]="business().name" class="thumb" />
        }
        <div>
          <h1>{{ business().name }}</h1>
          <p class="slug">{{ business().slug }}</p>
        </div>
      </div>

      <div class="actions">
        <button type="button" class="btn">{{ 'BUSINESS_DETAIL.SAVE' | transloco }}</button>
        <button type="button" class="btn">{{ 'BUSINESS_DETAIL.SHARE' | transloco }}</button>
      </div>

      <div class="meta">
        <span class="tag">{{ business().category.name }}</span>
        @if (rating() !== null) {
          <span>★ {{ rating() }}</span>
        }
        <span>{{ business().location.address }}</span>
      </div>
    </header>
  `,
  styles: [`
    .header { display: flex; flex-wrap: wrap; gap: 16px; justify-content: space-between; }
    .identity { display: flex; gap: 16px; align-items: center; }
    .thumb { width: 72px; height: 72px; border-radius: 12px; object-fit: cover; }
    h1 { margin: 0; font-size: 32px; }
    .slug { margin: 4px 0 0; color: var(--text-secondary); font-size: 14px; }
    .actions { display: flex; gap: 8px; align-items: flex-start; }
    .meta { display: flex; flex-wrap: wrap; gap: 12px; align-items: center; width: 100%; color: var(--text-secondary); font-size: 14px; }
    .tag { padding: 4px 10px; border-radius: 999px; background: var(--mint-wash); color: var(--accent-text); font-weight: 700; }
  `],
})
export class BusinessHeaderComponent {
  readonly business = input.required<BusinessDetail>();
  readonly rating = input<number | null>(null);
}