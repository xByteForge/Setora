import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideCheck, LucideHeart, LucideShare2, LucideStar } from '@lucide/angular';
import { FavoriteService } from '../../../core/services/favourite.service';
import { AuthPromptService } from '../../../core/services/auth-prompt.service';
import { ConfirmModalComponent } from '../../../core/layout/confirm-modal/confirm-modal.component';
import { BusinessDetail } from '../../../core/ui-models/business-detail.model';
import { copyToClipboard } from '../../../core/utils/clipboard.utils';

@Component({
  selector: 'app-business-header',
  standalone: true,
  imports: [
    TranslocoModule,
    DecimalPipe,
    LucideHeart,
    LucideShare2,
    LucideStar,
    LucideCheck,
    ConfirmModalComponent,
  ],
  templateUrl: './business-header.component.html',
  styleUrl: './business-header.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessHeaderComponent {
  readonly business = input.required<BusinessDetail>();
  readonly rating = input<number | null>(null);
  readonly favorites = inject(FavoriteService);
  private readonly authPrompt = inject(AuthPromptService);

  readonly shareState = signal<'idle' | 'copied' | 'failed'>('idle');
  readonly confirmRemoveOpen = signal(false);
  private resetTimer: ReturnType<typeof setTimeout> | null = null;

  isSaved(): boolean {
    return this.favorites.isFavorite(this.business().id);
  }

  onSaveClick(): void {
    if (!this.authPrompt.require('AUTH_PROMPT.REASON.SAVE')) return;
    if (this.isSaved()) {
      this.confirmRemoveOpen.set(true);
      return;
    }
    this.favorites.toggle(this.business().id);
  }

  cancelRemove(): void {
    this.confirmRemoveOpen.set(false);
  }

  confirmRemove(): void {
    this.favorites.toggle(this.business().id);
    this.confirmRemoveOpen.set(false);
  }

  async share(): Promise<void> {
    const b = this.business();
    const url = `${window.location.origin}/business/${b.id}/${b.slug}`;
    const copied = await copyToClipboard(url);

    this.shareState.set(copied ? 'copied' : 'failed');

    if (this.resetTimer !== null) clearTimeout(this.resetTimer);
    this.resetTimer = setTimeout(() => {
      this.shareState.set('idle');
      this.resetTimer = null;
    }, 2000);
  }
}
