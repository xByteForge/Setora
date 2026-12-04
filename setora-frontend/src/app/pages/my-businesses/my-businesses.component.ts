import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideMapPin, LucidePencil } from '@lucide/angular';
import { PaginationComponent } from '../../core/layout/pagination/pagination.component';
import { UniversalSearchComponent } from '../../core/layout/universal-search/universal-search.component';
import { BusinessService } from '../../core/services/business.service';

const PAGE_SIZE_DEFAULT = 6;

@Component({
  selector: 'app-my-businesses',
  standalone: true,
  imports: [
    RouterLink,
    TranslocoModule,
    PaginationComponent,
    LucideMapPin,
    LucidePencil,
    UniversalSearchComponent,
  ],
  templateUrl: './my-businesses.component.html',
  styleUrl: './my-businesses.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MyBusinessesComponent {
  private readonly businessService = inject(BusinessService);

  readonly allBusinesses = this.businessService.ownedBusinesses;

  readonly page = signal(1);
  readonly pageSize = signal(PAGE_SIZE_DEFAULT);

  readonly total = computed(() => this.allBusinesses().length);

  readonly pagedBusinesses = computed(() => {
    const start = (this.page() - 1) * this.pageSize();
    return this.allBusinesses().slice(start, start + this.pageSize());
  });

  readonly imageFailed = signal<Set<number>>(new Set());

  getInitials(name: string): string {
    return name
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((w) => w[0].toUpperCase())
      .join('');
  }

  onImageError(id: number): void {
    this.imageFailed.update((set) => new Set(set).add(id));
  }

  isImageFailed(id: number): boolean {
    return this.imageFailed().has(id);
  }

  setPage(p: number): void {
    this.page.set(p);
  }

  setPageSize(size: number): void {
    this.pageSize.set(size);
    this.page.set(1);
  }
}
