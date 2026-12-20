import { Injectable, signal } from '@angular/core';

export type ToastVariant = 'success' | 'danger';

export interface ToastItem {
  id: number;
  key: string;
  variant: ToastVariant;
}

const MAX_TOASTS = 5;

@Injectable({ providedIn: 'root' })
export class ToastService {
  private nextId = 1;
  private readonly timers = new Map<number, ReturnType<typeof setTimeout>>();

  readonly toasts = signal<ToastItem[]>([]);

  show(key: string, variant: ToastVariant = 'success', durationMs = 4500): void {
    const id = this.nextId++;
    const item: ToastItem = { id, key, variant };

    this.toasts.update((list) => {
      const next = [...list, item];
      if (next.length > MAX_TOASTS) {
        const overflow = next.splice(0, next.length - MAX_TOASTS);
        for (const removed of overflow) {
          this.clearTimer(removed.id);
        }
      }
      return next;
    });

    const timer = setTimeout(() => {
      this.dismiss(id);
    }, durationMs);
    this.timers.set(id, timer);
  }

  dismiss(id?: number): void {
    if (id === undefined) {
      for (const timer of this.timers.values()) {
        clearTimeout(timer);
      }
      this.timers.clear();
      this.toasts.set([]);
      return;
    }

    this.clearTimer(id);
    this.toasts.update((list) => list.filter((t) => t.id !== id));
  }

  private clearTimer(id: number): void {
    const timer = this.timers.get(id);
    if (timer !== undefined) {
      clearTimeout(timer);
      this.timers.delete(id);
    }
  }
}
