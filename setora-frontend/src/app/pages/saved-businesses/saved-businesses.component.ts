import { ChangeDetectionStrategy, Component, effect, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { TranslocoModule } from '@ngneat/transloco';
import { finalize, map } from 'rxjs';
import { BusinessListComponent } from '../discover/business-list/business-list.component';
import { PaginationComponent } from '../../core/layout/pagination/pagination.component';
import { ConfirmModalComponent } from '../../core/layout/confirm-modal/confirm-modal.component';
import { FavoriteService } from '../../core/services/favourite.service';
import { SavedBusinessesService } from '../../core/services/saved-businesses.service';
import { PageResult } from '../../core/ui-models/page-result.model';
import { BusinessListItem } from '../../core/ui-models/business-list-item.model';

@Component({
  selector: 'app-saved-businesses',
  standalone: true,
  imports: [TranslocoModule, BusinessListComponent, PaginationComponent, ConfirmModalComponent],
  templateUrl: './saved-businesses.component.html',
  styleUrl: './saved-businesses.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SavedBusinessesComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly favorites = inject(FavoriteService);
  private readonly savedApi = inject(SavedBusinessesService);

  readonly page = signal(1);
  readonly pageSize = signal(6);
  readonly loading = signal(true);
  readonly pendingRemoveId = signal<number | null>(null);
  private readonly favoritesReady = signal(false);
  readonly result = signal<PageResult<BusinessListItem>>({
    content: [],
    totalElements: 0,
    totalPages: 0,
    number: 0,
    size: 6,
  });

  private readonly userId = toSignal(
    this.route.paramMap.pipe(map((p) => Number(p.get('userId')))),
    { initialValue: 0 },
  );

  constructor() {
    this.favorites
      .load()
      .pipe(
        finalize(() => this.favoritesReady.set(true)),
        takeUntilDestroyed(),
      )
      .subscribe();

    effect((onCleanup) => {
      if (!this.favoritesReady()) return;

      const ids = this.favorites.savedIds();
      const page = this.page();
      const size = this.pageSize();
      const userId = this.userId();
      this.loading.set(true);

      const sub = this.savedApi.getSaved(userId, ids, page, size).subscribe((r) => {
        if (r.content.length === 0 && page > 1) {
          this.page.set(page - 1);
          return;
        }
        this.result.set(r);
        this.loading.set(false);
      });
      onCleanup(() => sub.unsubscribe());
    });
  }

  onView(id: number): void {
    void this.router.navigate(['/business', id], { queryParams: { from: 'saved' } });
  }

  requestRemove(id: number): void {
    this.pendingRemoveId.set(id);
  }

  cancelRemove(): void {
    this.pendingRemoveId.set(null);
  }

  confirmRemove(): void {
    const id = this.pendingRemoveId();
    if (id !== null) {
      this.favorites.toggle(id);
      this.pendingRemoveId.set(null);
    }
  }

  onPageSize(size: number): void {
    this.pageSize.set(size);
    this.page.set(1);
  }
}
