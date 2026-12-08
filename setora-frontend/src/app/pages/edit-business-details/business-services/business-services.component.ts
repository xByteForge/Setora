import {
  ChangeDetectionStrategy,
  Component,
  HostListener,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslocoModule } from '@ngneat/transloco';
import {
  LucideChevronRight,
  LucideEllipsisVertical,
  LucidePencil,
  LucidePlus,
  LucideTrash,
} from '@lucide/angular';
import { PaginationComponent } from '../../../core/layout/pagination/pagination.component';
import { ManagedService } from '../business-management.model';

@Component({
  selector: 'app-business-services',
  standalone: true,
  imports: [
    TranslocoModule,
    ReactiveFormsModule,
    PaginationComponent,
    LucideChevronRight,
    LucideEllipsisVertical,
    LucidePencil,
    LucidePlus,
    LucideTrash,
  ],
  templateUrl: './business-services.component.html',
  styleUrls: ['../business-management-shared.css', './business-services.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessServicesComponent {
  private readonly fb = inject(NonNullableFormBuilder);

  readonly businessName = input.required<string>();
  readonly services = input.required<ManagedService[]>();

  readonly serviceSaved = output<{ id: number | null; data: Omit<ManagedService, 'id'> }>();
  readonly serviceDeleted = output<number>();

  readonly page = signal(1);
  readonly pageSize = signal(4);

  readonly total = computed(() => this.services().length);
  readonly totalPages = computed(() => Math.max(1, Math.ceil(this.total() / this.pageSize())));
  readonly safePage = computed(() => Math.min(this.page(), this.totalPages()));

  readonly pagedServices = computed(() => {
    const start = (this.safePage() - 1) * this.pageSize();
    return this.services().slice(start, start + this.pageSize());
  });

  readonly openMenuId = signal<number | null>(null);

  /* ---------------- Edit / Add modal ---------------- */

  readonly formModalOpen = signal(false);
  readonly editingService = signal<ManagedService | null>(null);
  readonly submitted = signal(false);

  readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(80)]],
    description: ['', [Validators.maxLength(240)]],
    price: [100, [Validators.required, Validators.min(0)]],
    durationMinutes: [60, [Validators.required, Validators.min(5)]],
  });

  /* ---------------- Delete confirmation modal ---------------- */

  readonly deleteTarget = signal<ManagedService | null>(null);

  toggleMenu(id: number, event: MouseEvent): void {
    event.stopPropagation();
    this.openMenuId.update((curr) => (curr === id ? null : id));
  }

  closeMenu(): void {
    this.openMenuId.set(null);
  }

  openAddModal(): void {
    this.closeMenu();
    this.editingService.set(null);
    this.submitted.set(false);
    this.form.reset({
      name: '',
      description: '',
      price: 100,
      durationMinutes: 60,
    });
    this.formModalOpen.set(true);
  }

  openEditModal(service: ManagedService): void {
    this.closeMenu();
    this.editingService.set(service);
    this.submitted.set(false);
    this.form.reset({
      name: service.name,
      description: service.description,
      price: service.price,
      durationMinutes: service.durationMinutes,
    });
    this.formModalOpen.set(true);
  }

  closeFormModal(): void {
    this.formModalOpen.set(false);
    this.editingService.set(null);
  }

  saveService(): void {
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) return;

    const raw = this.form.getRawValue();
    this.serviceSaved.emit({
      id: this.editingService()?.id ?? null,
      data: {
        name: raw.name.trim(),
        description: raw.description.trim(),
        price: Number(raw.price),
        durationMinutes: Number(raw.durationMinutes),
      },
    });
    this.closeFormModal();
  }

  openDeleteModal(service: ManagedService): void {
    this.closeMenu();
    this.deleteTarget.set(service);
  }

  closeDeleteModal(): void {
    this.deleteTarget.set(null);
  }

  confirmDelete(): void {
    const target = this.deleteTarget();
    if (!target) return;
    this.serviceDeleted.emit(target.id);
    this.deleteTarget.set(null);
    const nextTotal = Math.max(0, this.total() - 1);
    const nextMaxPage = Math.max(1, Math.ceil(nextTotal / this.pageSize()));
    if (this.page() > nextMaxPage) {
      this.page.set(nextMaxPage);
    }
  }

  showError(field: 'name' | 'price' | 'durationMinutes'): boolean {
    const c = this.form.controls[field];
    return c.invalid && (c.touched || this.submitted());
  }

  setPage(p: number): void {
    this.page.set(p);
    this.closeMenu();
  }

  setPageSize(size: number): void {
    this.pageSize.set(size);
    this.page.set(1);
    this.closeMenu();
  }

  @HostListener('document:click')
  onDocumentClick(): void {
    this.openMenuId.set(null);
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.deleteTarget()) {
      this.closeDeleteModal();
    } else if (this.formModalOpen()) {
      this.closeFormModal();
    } else if (this.openMenuId() !== null) {
      this.closeMenu();
    }
  }
}
