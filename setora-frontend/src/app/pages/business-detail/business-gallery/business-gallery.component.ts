import { ChangeDetectionStrategy, Component, input, signal } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';

@Component({
  selector: 'app-business-gallery',
  standalone: true,
  imports: [TranslocoModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (photos().length > 0) {
      <section class="gallery" [attr.aria-label]="'BUSINESS_DETAIL.GALLERY' | transloco">
        <div class="stage">
          <img [src]="photos()[index()]" alt="" />
          @if (photos().length > 1) {
            <button type="button" class="nav nav--prev" (click)="prev()"
                    [attr.aria-label]="'BUSINESS_DETAIL.PREV' | transloco">‹</button>
            <button type="button" class="nav nav--next" (click)="next()"
                    [attr.aria-label]="'BUSINESS_DETAIL.NEXT' | transloco">›</button>
          }
          <span class="counter">{{ index() + 1 }} / {{ photos().length }}</span>
        </div>

        <div class="thumbs">
          @for (src of photos(); track $index; let i = $index) {
            <button type="button" class="thumb" [class.is-active]="i === index()" (click)="index.set(i)">
              <img [src]="src" alt="" />
            </button>
          }
        </div>
      </section>
    }
  `,
  styles: [`
    .stage { position: relative; height: 420px; border-radius: 16px; overflow: hidden; }
    .stage img { width: 100%; height: 100%; object-fit: cover; display: block; }
    .nav { position: absolute; top: 50%; transform: translateY(-50%); width: 44px; height: 44px; border: 0; border-radius: 50%; background: var(--paper); color: var(--ink); font-size: 24px; cursor: pointer; }
    .nav--prev { left: 16px; }
    .nav--next { right: 16px; }
    .counter { position: absolute; right: 16px; bottom: 16px; padding: 4px 10px; border-radius: 8px; background: #000000aa; color: #fff; font-size: 13px; }
    .thumbs { display: flex; gap: 8px; margin-top: 12px; }
    .thumb { width: 72px; height: 56px; padding: 0; border: 2px solid transparent; border-radius: 8px; overflow: hidden; cursor: pointer; background: none; }
    .thumb.is-active { border-color: var(--brand-mint); }
    .thumb img { width: 100%; height: 100%; object-fit: cover; display: block; }
  `],
})
export class BusinessGalleryComponent {
  readonly photos = input<string[]>([]);
  readonly index = signal(0);

  prev(): void {
    const n = this.photos().length;
    this.index.update((i) => (i - 1 + n) % n);
  }

  next(): void {
    const n = this.photos().length;
    this.index.update((i) => (i + 1) % n);
  }
}