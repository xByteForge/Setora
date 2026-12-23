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
import {
  AbstractControl,
  NonNullableFormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { TranslocoModule } from '@ngneat/transloco';
import {
  LucideChevronRight,
  LucideEllipsisVertical,
  LucidePencil,
  LucidePlus,
  LucideTrash,
} from '@lucide/angular';
import { PaginationComponent } from '../../../core/layout/pagination/pagination.component';
import { ManagedService, ManagedServiceSaveEvent } from '../business-management.model';
import type { PaymentMethod } from '../../../core/models/enums/payment-method.model';
import type { ServiceType } from '../../../core/models/service-type.model';
import {
  ServiceTypeComboboxComponent,
  ServiceTypeSelection,
} from './service-type-combobox/service-type-combobox.component';

function serviceTypeValidator(
  control: AbstractControl<ServiceTypeSelection | null>,
): ValidationErrors | null {
  const value = control.value;
  if (!value) return { required: true };
  if (value.id != null) return null;
  const trimmed = value.name.trim().replace(/\s+/g, ' ');
  if (trimmed.length < 2) return { minlength: true };
  if (trimmed.length > 100) return { maxlength: true };
  return null;
}

@Component({
  selector: 'app-business-services',
  standalone: true,
  imports: [
    TranslocoModule,
    ReactiveFormsModule,
    PaginationComponent,
    ServiceTypeComboboxComponent,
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
  readonly serviceTypes = input<ServiceType[]>([]);
  readonly serviceTypesLoading = input(false);

  readonly serviceSaved = output<ManagedServiceSaveEvent>();
  readonly serviceDeleted = output<number>();
  readonly pageChanged = output<number>();
  readonly pageSizeChanged = output<number>();
  readonly modalOpened = output<void>();

  readonly page = input(1);
  readonly pageSize = input(4);
  readonly total = input(0);
  readonly loading = input(false);
  readonly loadError = input<string | null>(null);
  readonly mutationPending = input(false);
  readonly mutationError = input<string | null>(null);
  readonly totalPages = computed(() => Math.max(1, Math.ceil(this.total() / this.pageSize())));
  readonly safePage = computed(() => Math.min(this.page(), this.totalPages()));
  readonly pagedServices = computed(() => this.services());

  readonly openMenuId = signal<number | null>(null);

  /* ---------------- Edit / Add modal ---------------- */

  readonly formModalOpen = signal(false);
  readonly editingService = signal<ManagedService | null>(null);
  readonly submitted = signal(false);

  readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(80)]],
    serviceType: this.fb.control<ServiceTypeSelection | null>(null, [serviceTypeValidator]),
    description: ['', [Validators.maxLength(240)]],
    price: [100, [Validators.required, Validators.min(0)]],
    durationMinutes: [60, [Validators.required, Validators.min(5)]],
    active: [true],
    paymentMethod: this.fb.control<PaymentMethod>('PHYSICAL'),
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
    this.modalOpened.emit();
    this.closeMenu();
    this.editingService.set(null);
    this.submitted.set(false);
    this.form.reset({
      name: '',
      serviceType: null,
      description: '',
      price: 100,
      durationMinutes: 60,
      active: true,
      paymentMethod: 'PHYSICAL',
    });
    this.formModalOpen.set(true);
  }

  openEditModal(service: ManagedService): void {
    this.modalOpened.emit();
    this.closeMenu();
    this.editingService.set(service);
    this.submitted.set(false);
    this.form.reset({
      name: service.name,
      serviceType: service.type ? { id: service.type.id, name: service.type.name } : null,
      description: service.description,
      price: service.price,
      durationMinutes: service.durationMinutes,
      active: service.active ?? true,
      paymentMethod: service.paymentMethod ?? 'PHYSICAL',
    });
    this.formModalOpen.set(true);
  }

  closeFormModal(force = false): void {
    if (!force && this.mutationPending()) return;
    this.formModalOpen.set(false);
    this.editingService.set(null);
  }

  saveService(): void {
    if (this.mutationPending()) return;
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) return;

    const raw = this.form.getRawValue();
    const selectedType = raw.serviceType;
    this.serviceSaved.emit({
      id: this.editingService()?.id ?? null,
      data: {
        name: raw.name.trim(),
        description: raw.description.trim(),
        price: Number(raw.price),
        durationMinutes: Number(raw.durationMinutes),
        active: raw.active,
        paymentMethod: raw.paymentMethod,
        serviceTypeId: selectedType?.id ?? null,
        serviceTypeName: selectedType && selectedType.id === null ? selectedType.name.trim() : null,
      },
    });
  }

  openDeleteModal(service: ManagedService): void {
    this.modalOpened.emit();
    this.closeMenu();
    this.deleteTarget.set(service);
  }

  closeDeleteModal(force = false): void {
    if (!force && this.mutationPending()) return;
    this.deleteTarget.set(null);
  }

  confirmDelete(): void {
    if (this.mutationPending()) return;
    const target = this.deleteTarget();
    if (!target) return;
    this.serviceDeleted.emit(target.id);
  }

  showError(field: 'name' | 'serviceType' | 'price' | 'durationMinutes'): boolean {
    const c = this.form.controls[field];
    return c.invalid && (c.touched || this.submitted());
  }

  setPage(p: number): void {
    this.pageChanged.emit(p);
    this.closeMenu();
  }

  setPageSize(size: number): void {
    this.pageSizeChanged.emit(size);
    this.closeMenu();
  }

  @HostListener('document:click')
  onDocumentClick(): void {
    this.openMenuId.set(null);
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.deleteTarget()) this.closeDeleteModal();
    else if (this.formModalOpen()) this.closeFormModal();
    else if (this.openMenuId() !== null) this.closeMenu();
  }
}
