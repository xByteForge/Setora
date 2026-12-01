import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, input } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideHeart, LucideShare2, LucideStar } from '@lucide/angular';
import { FavoriteService } from '../../../core/services/favourite.service';
import { BusinessDetail } from '../../../core/ui-models/business-detail.model';
import { ToastService } from '../../../core/services/toast.service';
import { copyToClipboard } from '../../../core/utils/clipboard.utils';


@Component({
  selector: 'app-business-header',
  standalone: true,
  imports: [TranslocoModule, DecimalPipe, LucideHeart, LucideShare2, LucideStar],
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
        <button
          type="button"
          class="btn"
          [class.is-on]="isSaved()"
          [attr.aria-pressed]="isSaved()"
          (click)="favorites.toggle(business().id)"
        >
          <svg lucideHeart [size]="18" aria-hidden="true"></svg>
          <span>{{ (isSaved() ? 'BUSINESS_DETAIL.SAVED' : 'BUSINESS_DETAIL.SAVE') | transloco }}</span>
        </button>

        <button type="button" class="btn" (click)="share()">
          <svg lucideShare2 [size]="18" aria-hidden="true"></svg>
          <span>{{ 'BUSINESS_DETAIL.SHARE' | transloco }}</span>
        </button>
      </div>

      <div class="meta">
        <span class="tag">{{ business().category.name }}</span>
        @if (rating() !== null) {
          <span class="rating">
            <svg lucideStar [size]="16" class="is-on" aria-hidden="true"></svg>
            {{ rating()! | number: '1.1-1' }}
          </span>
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
    .btn {
      display: inline-flex; align-items: center; gap: 8px; height: 40px; padding: 0 14px;
      border: 1px solid var(--control-border); border-radius: 8px; background: var(--paper);
      color: var(--ink); font: inherit; font-size: 14px; font-weight: 700; cursor: pointer;
    }
    .btn:hover { background: var(--mint-wash); }
    .btn:focus-visible { outline: 2px solid var(--focus); outline-offset: 2px; }
    .btn.is-on svg { fill: currentColor; color: var(--status-cancelled); }
    .meta { display: flex; flex-wrap: wrap; gap: 12px; align-items: center; width: 100%; color: var(--text-secondary); font-size: 14px; }
    .tag { padding: 4px 10px; border-radius: 999px; background: var(--mint-wash); color: var(--accent-text); font-weight: 700; }
    .rating { display: inline-flex; align-items: center; gap: 4px; color: var(--ink); font-weight: 700; }
    .rating svg { fill: var(--brand-mint); color: var(--brand-mint); }
  `],
})
export class BusinessHeaderComponent {
  readonly business = input.required<BusinessDetail>();
  readonly rating = input<number | null>(null);
  readonly favorites = inject(FavoriteService);

  isSaved(): boolean {
    return this.favorites.isFavorite(this.business().id);
  }

  private readonly toast = inject(ToastService);

  async share(): Promise<void> {
    const b = this.business();
    const url = `${window.location.origin}/business/${b.id}/${b.slug}`;
    const copied = await copyToClipboard(url);
    this.toast.show(copied ? 'BUSINESS_DETAIL.LINK_COPIED' : 'BUSINESS_DETAIL.LINK_COPY_FAILED');
  }
}