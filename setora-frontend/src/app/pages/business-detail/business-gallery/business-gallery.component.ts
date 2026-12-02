import { ChangeDetectionStrategy, Component, input, signal } from '@angular/core';
import { TranslocoModule } from '@ngneat/transloco';

@Component({
  selector: 'app-business-gallery',
  standalone: true,
  imports: [TranslocoModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './business-gallery.component.html',
  styleUrl: './business-gallery.component.css',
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