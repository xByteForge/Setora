import { ChangeDetectionStrategy, Component, computed, input, signal } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';

@Component({
  selector: 'app-business-gallery',
  standalone: true,
  imports: [TranslocoModule],
  templateUrl: './business-gallery.component.html',
  styleUrl: './business-gallery.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessGalleryComponent {
  readonly photos = input<string[]>([]);
  readonly index = signal(0);

  /** URL-urile care nu s-au încărcat corect. Sunt scoase din carusel. */
  private readonly failed = signal<ReadonlySet<string>>(new Set());

  readonly visible = computed(() => this.photos().filter((p) => !this.failed().has(p)));

  readonly current = computed(() =>
    Math.min(this.index(), Math.max(0, this.visible().length - 1)),
  );

  /** Eroare de rețea sau format invalid. */
  onError(src: string): void {
    this.markFailed(src);
  }

  /** Imaginea „s-a încărcat”, dar fără dimensiuni: de obicei un răspuns gol sau invalid. */
  onLoad(event: Event, src: string): void {
    const img = event.target as HTMLImageElement;
    if (img.naturalWidth === 0) this.markFailed(src);
  }

  prev(): void {
    const n = this.visible().length;
    if (n === 0) return;
    this.index.set((this.current() - 1 + n) % n);
  }

  next(): void {
    const n = this.visible().length;
    if (n === 0) return;
    this.index.set((this.current() + 1) % n);
  }

  private markFailed(src: string): void {
    this.failed.update((s) => new Set(s).add(src));
  }
}