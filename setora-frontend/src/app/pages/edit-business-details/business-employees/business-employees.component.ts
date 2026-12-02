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
  LucideCheck,
  LucideChevronRight,
  LucideEllipsisVertical,
  LucidePencil,
  LucidePlus,
  LucideUserMinus,
} from '@lucide/angular';
import { PaginationComponent } from '../../../core/layout/pagination/pagination.component';
import { ManagedEmployee, ManagedService } from '../business-management.model';

@Component({
  selector: 'app-business-employees',
  standalone: true,
  imports: [
    TranslocoModule,
    ReactiveFormsModule,
    PaginationComponent,
    LucideCheck,
    LucideChevronRight,
    LucideEllipsisVertical,
    LucidePencil,
    LucidePlus,
    LucideUserMinus,
  ],
  templateUrl: './business-employees.component.html',
  styleUrls: ['../business-management-shared.css', './business-employees.component.css'],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessEmployeesComponent {
  private readonly fb = inject(NonNullableFormBuilder);

  readonly businessName = input.required<string>();
  readonly employees = input.required<ManagedEmployee[]>();
  readonly services = input.required<ManagedService[]>();

  readonly employeeSaved = output<{ id: number | null; data: Omit<ManagedEmployee, 'id'> }>();
  readonly employeeRemoved = output<number>();

  readonly page = signal(1);
  readonly pageSize = signal(3);

  readonly total = computed(() => this.employees().length);
  readonly totalPages = computed(() => Math.max(1, Math.ceil(this.total() / this.pageSize())));
  readonly safePage = computed(() => Math.min(this.page(), this.totalPages()));

  readonly pagedEmployees = computed(() => {
    const start = (this.safePage() - 1) * this.pageSize();
    return this.employees().slice(start, start + this.pageSize());
  });

  readonly servicesById = computed(() => {
    const map = new Map<number, ManagedService>();
    for (const s of this.services()) {
      map.set(s.id, s);
    }
    return map;
  });

  readonly openMenuId = signal<number | null>(null);

  /* ---------------- Edit / Add modal ---------------- */

  readonly formModalOpen = signal(false);
  readonly editingEmployee = signal<ManagedEmployee | null>(null);
  readonly submitted = signal(false);

  readonly selectedServiceIds = signal<number[]>([]);
  readonly draftPrices = signal<Record<number, number>>({});
  readonly isActiveDraft = signal(true);

  readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(80)]],
    role: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(80)]],
    phone: ['', [Validators.pattern(/^$|^[0-9+][0-9 .()-]{5,18}$/)]],
  });

  /* ---------------- Remove confirmation modal ---------------- */

  readonly removeTarget = signal<ManagedEmployee | null>(null);

  employeeServiceNames(employee: ManagedEmployee): string[] {
    const map = this.servicesById();
    return employee.serviceIds
      .map((id) => map.get(id)?.name)
      .filter((name): name is string => Boolean(name));
  }

  toggleMenu(id: number, event: MouseEvent): void {
    event.stopPropagation();
    this.openMenuId.update((curr) => (curr === id ? null : id));
  }

  closeMenu(): void {
    this.openMenuId.set(null);
  }

  openAddModal(): void {
    this.closeMenu();
    this.editingEmployee.set(null);
    this.submitted.set(false);
    this.form.reset({ name: '', role: '', phone: '' });
    this.selectedServiceIds.set([]);
    this.draftPrices.set(this.buildInitialPrices({}));
    this.isActiveDraft.set(true);
    this.formModalOpen.set(true);
  }

  openEditModal(employee: ManagedEmployee): void {
    this.closeMenu();
    this.editingEmployee.set(employee);
    this.submitted.set(false);
    this.form.reset({
      name: employee.name,
      role: employee.role,
      phone: employee.phone,
    });
    const validIds = employee.serviceIds.filter((id) => this.servicesById().has(id));
    this.selectedServiceIds.set(validIds);
    this.draftPrices.set(this.buildInitialPrices(employee.servicePrices));
    this.isActiveDraft.set(employee.active);
    this.formModalOpen.set(true);
  }

  closeFormModal(): void {
    this.formModalOpen.set(false);
    this.editingEmployee.set(null);
  }

  private buildInitialPrices(existing: Record<number, number>): Record<number, number> {
    const result: Record<number, number> = {};
    for (const s of this.services()) {
      result[s.id] = existing[s.id] ?? s.price;
    }
    return result;
  }

  isServiceSelected(serviceId: number): boolean {
    return this.selectedServiceIds().includes(serviceId);
  }

  toggleService(serviceId: number): void {
    this.selectedServiceIds.update((list) =>
      list.includes(serviceId) ? list.filter((id) => id !== serviceId) : [...list, serviceId],
    );
  }

  servicePrice(serviceId: number, fallback: number): number {
    return this.draftPrices()[serviceId] ?? fallback;
  }

  onPriceChange(serviceId: number, event: Event): void {
    const raw = Number((event.target as HTMLInputElement).value);
    const val = Number.isFinite(raw) && raw >= 0 ? raw : 0;
    this.draftPrices.update((prices) => ({ ...prices, [serviceId]: val }));
  }

  toggleActive(): void {
    this.isActiveDraft.update((v) => !v);
  }

  saveEmployee(): void {
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) return;

    const raw = this.form.getRawValue();
    const chosenIds = this.selectedServiceIds();
    const prices: Record<number, number> = {};
    for (const id of chosenIds) {
      const base = this.servicesById().get(id)?.price ?? 0;
      prices[id] = this.draftPrices()[id] ?? base;
    }

    this.employeeSaved.emit({
      id: this.editingEmployee()?.id ?? null,
      data: {
        name: raw.name.trim(),
        role: raw.role.trim(),
        phone: raw.phone.trim(),
        active: this.isActiveDraft(),
        serviceIds: chosenIds,
        servicePrices: prices,
      },
    });
    this.closeFormModal();
  }

  openRemoveModal(employee: ManagedEmployee): void {
    this.closeMenu();
    this.removeTarget.set(employee);
  }

  closeRemoveModal(): void {
    this.removeTarget.set(null);
  }

  confirmRemove(): void {
    const target = this.removeTarget();
    if (!target) return;
    this.employeeRemoved.emit(target.id);
    this.removeTarget.set(null);
    const nextTotal = Math.max(0, this.total() - 1);
    const nextMaxPage = Math.max(1, Math.ceil(nextTotal / this.pageSize()));
    if (this.page() > nextMaxPage) {
      this.page.set(nextMaxPage);
    }
  }

  showError(field: 'name' | 'role' | 'phone'): boolean {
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
    if (this.removeTarget()) {
      this.closeRemoveModal();
    } else if (this.formModalOpen()) {
      this.closeFormModal();
    } else if (this.openMenuId() !== null) {
      this.closeMenu();
    }
  }
}
