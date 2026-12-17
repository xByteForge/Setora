import { Injectable, signal } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class ToastService {
  readonly toast = signal<{ key: string } | null>(null);
  private timer: ReturnType<typeof setTimeout> | null = null;

  show(key: string, durationMs = 3000): void {
    if (this.timer !== null) clearTimeout(this.timer);
    this.toast.set({ key });
    this.timer = setTimeout(() => {
      this.toast.set(null);
      this.timer = null;
    }, durationMs);
  }
}
