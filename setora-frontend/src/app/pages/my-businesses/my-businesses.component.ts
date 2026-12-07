import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideMapPin, LucidePencil } from '@lucide/angular';
import { PaginationComponent } from '../../core/layout/pagination/pagination.component';
import { UniversalSearchComponent } from '../../core/layout/universal-search/universal-search.component';
import { BusinessService } from '../../core/services/business.service';
import { PageResult } from '../../core/ui-models/page-result.model';
import { BusinessListItem } from '../../core/ui-models/business-list-item.model';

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

  readonly loading = signal(true);
  readonly error = signal<string | null>(null);
  readonly result = signal<PageResult<BusinessListItem> | null>(null);

  readonly page = signal(1);
  readonly pageSize = signal(PAGE_SIZE_DEFAULT);

  readonly total = computed(() => this.result()?.totalElements ?? 0);
  readonly pagedBusinesses = computed(() => this.result()?.content ?? []);

  readonly imageFailed = signal<Set<number>>(new Set());

  constructor() {
    effect((onCleanup) => {
      const page = this.page();
      const size = this.pageSize();
      this.businessService.ownedRefreshTrigger();

      this.loading.set(true);
      this.error.set(null);

      const sub = this.businessService.getMyBusinesses(page, size).subscribe({
        next: (res) => {
          if (res.totalPages > 0 && page > res.totalPages) {
            untracked(() => this.page.set(res.totalPages));
            return;
          }
          this.result.set(res);
          this.imageFailed.set(new Set());
          this.loading.set(false);
        },
        error: () => {
          this.error.set('Failed to load your businesses.');
          this.loading.set(false);
        },
      });

      onCleanup(() => sub.unsubscribe());
    });
  }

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
