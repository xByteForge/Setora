import { Injectable, signal } from '@angular/core';

export interface CrumbItem {
  label?: string;
  labelKey?: string;
  url?: string;
}

@Injectable({ providedIn: 'root' })
export class BreadcrumbService {
  private readonly trail = signal<CrumbItem[] | null>(null);
  readonly override = this.trail.asReadonly();

  set(trail: CrumbItem[]): void {
    this.trail.set(trail);
  }

  clear(): void {
    this.trail.set(null);
  }
}
