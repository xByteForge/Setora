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
  templateUrl: './business-header.component.html',
  styleUrl: './business-header.component.css',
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
