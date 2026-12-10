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
import type {
  EmployeeSaveEvent,
  ManagedEmployee,
  ManagedService,
} from '../business-management.model';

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
  readonly servicesLoading = input(false);
  readonly servicesLoadError = input<string | null>(null);

  readonly page = input(1);
  readonly pageSize = input(3);
  readonly total = input(0);
  readonly loading = input(false);
  readonly loadError = input<string | null>(null);
  readonly mutationPending = input(false);
  readonly mutationError = input<string | null>(null);

  readonly employeeSaved = output<EmployeeSaveEvent>();
  readonly employeeRemoved = output<number>();
  readonly pageChanged = output<number>();
  readonly pageSizeChanged = output<number>();
  readonly modalOpened = output<void>();
  readonly retryLoad = output<void>();

  readonly totalPages = computed(() => Math.max(1, Math.ceil(this.total() / this.pageSize())));
  readonly safePage = computed(() => Math.min(this.page(), this.totalPages()));
  readonly pagedEmployees = computed(() => this.employees());

  readonly servicesById = computed(
    () => new Map(this.services().map((service) => [service.id, service])),
  );
  readonly openMenuId = signal<number | null>(null);

  readonly formModalOpen = signal(false);
  readonly editingEmployee = signal<ManagedEmployee | null>(null);
  readonly submitted = signal(false);
  readonly selectedServiceIds = signal<number[]>([]);
  readonly isActiveDraft = signal(true);

  readonly form = this.fb.group({
    firstName: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(100)]],
    lastName: ['', [Validators.required, Validators.pattern(/\S/), Validators.maxLength(100)]],
    username: ['', [Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    phone: ['', [Validators.maxLength(30), Validators.pattern(/^$|^[0-9+][0-9 .()-]{5,18}$/)]],
    password: [
      '',
      [
        Validators.required,
        Validators.minLength(8),
        Validators.pattern(/^(?=.*[a-z])(?=.*[A-Z])(?=.*[^a-zA-Z0-9]).{8,}$/),
      ],
    ],
    role: [
      '',
      [
        Validators.required,
        Validators.pattern(/\S/),
        Validators.minLength(2),
        Validators.maxLength(80),
      ],
    ],
  });

  readonly removeTarget = signal<ManagedEmployee | null>(null);

  employeeServiceNames(employee: ManagedEmployee): string[] {
    const names = this.servicesById();
    return employee.serviceIds
      .map((id) => names.get(id)?.name)
      .filter((name): name is string => Boolean(name));
  }

  toggleMenu(id: number, event: MouseEvent): void {
    event.stopPropagation();
    this.openMenuId.update((curr) => (curr === id ? null : id));
  }

  closeMenu(): void {
    this.openMenuId.set(null);
  }

  private setAccountInputsEnabled(enabled: boolean): void {
    const accountFields = [
      this.form.controls.firstName,
      this.form.controls.lastName,
      this.form.controls.username,
      this.form.controls.email,
      this.form.controls.phone,
      this.form.controls.password,
    ];
    for (const control of accountFields) {
      if (enabled) control.enable({ emitEvent: false });
      else control.disable({ emitEvent: false });
    }
  }

  openAddModal(): void {
    this.modalOpened.emit();
    this.closeMenu();
    this.editingEmployee.set(null);
    this.submitted.set(false);
    this.form.reset({
      firstName: '',
      lastName: '',
      username: '',
      email: '',
      phone: '',
      password: '',
      role: '',
    });
    this.setAccountInputsEnabled(true);
    this.selectedServiceIds.set([]);
    this.isActiveDraft.set(true);
    this.formModalOpen.set(true);
  }

  openEditModal(employee: ManagedEmployee): void {
    this.modalOpened.emit();
    this.closeMenu();
    this.editingEmployee.set(employee);
    this.submitted.set(false);
    this.form.reset({
      firstName: '',
      lastName: '',
      username: '',
      email: '',
      phone: '',
      password: '',
      role: employee.role,
    });

    this.setAccountInputsEnabled(false);
    this.selectedServiceIds.set([...employee.serviceIds]);
    this.isActiveDraft.set(employee.active);
    this.formModalOpen.set(true);
  }

  markCreated(employee: ManagedEmployee): void {
    this.editingEmployee.set(employee);
    this.form.controls.password.setValue('');
    this.setAccountInputsEnabled(false);
  }

  closeFormModal(force = false): void {
    if (!force && this.mutationPending()) return;
    this.formModalOpen.set(false);
    this.editingEmployee.set(null);
    this.form.controls.password.setValue('');
  }

  isServiceSelected(serviceId: number): boolean {
    return this.selectedServiceIds().includes(serviceId);
  }

  toggleService(serviceId: number): void {
    if (this.mutationPending()) return;
    this.selectedServiceIds.update((ids) =>
      ids.includes(serviceId) ? ids.filter((id) => id !== serviceId) : [...ids, serviceId],
    );
  }

  toggleActive(): void {
    if (!this.mutationPending()) this.isActiveDraft.update((active) => !active);
  }

  saveEmployee(): void {
    if (this.mutationPending()) return;
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) return;

    const raw = this.form.getRawValue();
    const employmentRole = raw.role.trim();
    const serviceIds = [...this.selectedServiceIds()];
    const active = this.isActiveDraft();
    const current = this.editingEmployee();

    if (current) {
      this.employeeSaved.emit({ id: current.id, employmentRole, active, serviceIds });
      return;
    }

    this.employeeSaved.emit({
      id: null,
      employmentRole,
      active,
      serviceIds,
      user: {
        firstName: raw.firstName.trim(),
        lastName: raw.lastName.trim(),
        username: raw.username.trim() || raw.firstName.trim(),
        email: raw.email.trim(),
        phoneNumber: raw.phone.trim() || null,
        password: raw.password,
        role: 'EMPLOYEE',
      },
    });
  }

  openRemoveModal(employee: ManagedEmployee): void {
    this.modalOpened.emit();
    this.closeMenu();
    this.removeTarget.set(employee);
  }

  closeRemoveModal(force = false): void {
    if (!force && this.mutationPending()) return;
    this.removeTarget.set(null);
  }

  confirmRemove(): void {
    if (this.mutationPending()) return;
    const target = this.removeTarget();
    if (target) this.employeeRemoved.emit(target.id);
  }

  showError(
    field: 'firstName' | 'lastName' | 'username' | 'email' | 'phone' | 'password' | 'role',
  ): boolean {
    const control = this.form.controls[field];
    return control.invalid && (control.touched || this.submitted());
  }

  setPage(page: number): void {
    this.pageChanged.emit(page);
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
    if (this.removeTarget()) this.closeRemoveModal();
    else if (this.formModalOpen()) this.closeFormModal();
    else if (this.openMenuId() !== null) this.closeMenu();
  }
}
