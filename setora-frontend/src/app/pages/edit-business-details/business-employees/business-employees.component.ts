import {
  ChangeDetectionStrategy,
  Component,
  HostListener,
  computed,
  effect,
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
import { Subscription } from 'rxjs';
import { PaginationComponent } from '../../../core/layout/pagination/pagination.component';
import {
  ExistingUserEmployeeApi,
  type EmployeeCandidate,
} from '../../../core/api/existing-user-employee.api';
import type { EmployeeSaveEvent, ManagedEmployee, ManagedService } from '../business-management.model';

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
  private readonly existingUserApi = inject(ExistingUserEmployeeApi);
  private lookupSubscription: Subscription | null = null;
  private readonly candidateResultLimit = 10; // matches the backend's PageRequest.of(0, 10)

  readonly businessId = input.required<number>();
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
  readonly servicesById = computed(() => new Map(this.services().map((service) => [service.id, service])));

  readonly openMenuId = signal<number | null>(null);
  readonly formModalOpen = signal(false);
  readonly editingEmployee = signal<ManagedEmployee | null>(null);
  readonly submitted = signal(false);
  readonly resolvingCandidate = signal(false);
  readonly selectedServiceIds = signal<number[]>([]);
  readonly draftPrices = signal<Record<number, number>>({});
  readonly isActiveDraft = signal(true);
  readonly removeTarget = signal<ManagedEmployee | null>(null);

  readonly form = this.fb.group({
    name: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(80)]],
    role: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(80)]],
    phone: ['', [Validators.pattern(/^$|^[0-9+][0-9 .()-]{5,18}$/)]],
  });

  constructor() {
    effect(() => {
      const message = this.mutationError();
      if (message && (this.formModalOpen() || this.removeTarget() !== null)) {
        this.notify(message);
      }
    });
    effect(() => {
      const message = this.loadError();
      if (message) this.notify(message);
    });
  }

  employeeServiceNames(employee: ManagedEmployee): string[] {
    const services = this.servicesById();
    return employee.serviceIds
      .map((id) => services.get(id)?.name)
      .filter((name): name is string => Boolean(name));
  }

  toggleMenu(id: number, event: MouseEvent): void {
    event.stopPropagation();
    this.openMenuId.update((current) => current === id ? null : id);
  }

  closeMenu(): void {
    this.openMenuId.set(null);
  }

  openAddModal(): void {
    this.modalOpened.emit();
    this.closeMenu();
    this.cancelLookup();
    this.editingEmployee.set(null);
    this.submitted.set(false);
    this.form.controls.name.enable({ emitEvent: false });
    this.form.controls.phone.enable({ emitEvent: false });
    this.form.reset({ name: '', role: '', phone: '' });
    this.selectedServiceIds.set([]);
    this.draftPrices.set(this.buildInitialPrices());
    this.isActiveDraft.set(true);
    this.formModalOpen.set(true);
  }

  openEditModal(employee: ManagedEmployee): void {
    this.modalOpened.emit();
    this.closeMenu();
    this.cancelLookup();
    this.editingEmployee.set(employee);
    this.submitted.set(false);
    this.form.controls.name.enable({ emitEvent: false });
    this.form.controls.phone.enable({ emitEvent: false });
    this.form.reset({ name: employee.name, role: employee.role, phone: employee.phone });
    this.form.controls.name.disable({ emitEvent: false });
    this.form.controls.phone.disable({ emitEvent: false });
    this.selectedServiceIds.set(employee.serviceIds.filter((id) => this.servicesById().has(id)));
    this.draftPrices.set(this.buildInitialPrices());
    this.isActiveDraft.set(employee.active);
    this.formModalOpen.set(true);
  }

  markCreated(employee: ManagedEmployee): void {
    this.cancelLookup();
    this.editingEmployee.set(employee);
    this.form.controls.name.setValue(employee.name, { emitEvent: false });
    this.form.controls.phone.setValue(employee.phone, { emitEvent: false });
    this.form.controls.name.disable({ emitEvent: false });
    this.form.controls.phone.disable({ emitEvent: false });
  }

  closeFormModal(force = false): void {
    if (!force && this.mutationPending()) return;
    this.cancelLookup();
    this.formModalOpen.set(false);
    this.editingEmployee.set(null);
  }

  private cancelLookup(): void {
    this.lookupSubscription?.unsubscribe();
    this.lookupSubscription = null;
    this.resolvingCandidate.set(false);
  }

  private buildInitialPrices(): Record<number, number> {
    const prices: Record<number, number> = {};
    for (const service of this.services()) prices[service.id] = service.price;
    return prices;
  }

  isServiceSelected(serviceId: number): boolean {
    return this.selectedServiceIds().includes(serviceId);
  }

  toggleService(serviceId: number): void {
    if (this.mutationPending() || this.resolvingCandidate()) return;
    this.selectedServiceIds.update((ids) =>
      ids.includes(serviceId) ? ids.filter((id) => id !== serviceId) : [...ids, serviceId],
    );
  }

  servicePrice(serviceId: number, fallback: number): number {
    return this.draftPrices()[serviceId] ?? fallback;
  }

  onPriceChange(serviceId: number, event: Event): void {
    const value = Number((event.target as HTMLInputElement).value);
    this.draftPrices.update((prices) => ({
      ...prices,
      [serviceId]: Number.isFinite(value) && value >= 0 ? value : 0,
    }));
  }

  toggleActive(): void {
    if (!this.mutationPending() && !this.resolvingCandidate()) {
      this.isActiveDraft.update((active) => !active);
    }
  }

  saveEmployee(): void {
    if (this.mutationPending() || this.resolvingCandidate()) return;
    this.submitted.set(true);
    this.form.markAllAsTouched();
    if (this.form.invalid) return;

    if (this.servicesLoading() || this.servicesLoadError()) {
      this.notify('The services have not loaded. Please try again after they are available.');
      return;
    }

    const serviceIds = [...this.selectedServiceIds()];

    const changedPrice = serviceIds.some((id) => {
      const base = this.servicesById().get(id)?.price;
      return base !== undefined && this.servicePrice(id, base) !== base;
    });
    if (changedPrice) {
      this.notify('Individual employee prices are not supported yet. Please restore the service prices or edit the base price in Services.');
      return;
    }

    const raw = this.form.getRawValue();
    const employmentRole = raw.role.trim();
    const active = this.isActiveDraft();
    const current = this.editingEmployee();

    if (current) {
      this.employeeSaved.emit({ id: current.id, employmentRole, active, serviceIds });
      return;
    }

    const name = raw.name.trim().replace(/\s+/g, ' ');
    const phone = raw.phone.trim();
    const digits = phone.replace(/\D/g, '');
    if (phone && digits.length < 7) {
      this.notify('Enter at least 7 phone digits to identify the existing account, or leave phone blank.');
      return;
    }

    const businessId = this.businessId();
    if (businessId <= 0) {
      this.notify('Invalid business ID.');
      return;
    }

    this.resolvingCandidate.set(true);
    this.lookupSubscription = this.existingUserApi
      .searchCandidates(businessId, phone || name)
      .subscribe({
        next: (candidates) => {
          this.lookupSubscription = null;
          this.resolvingCandidate.set(false);
          if (!this.formModalOpen() || this.editingEmployee()) return;
          if (candidates.length >= this.candidateResultLimit) {
            this.notify('Too many matching accounts. Please identify the user with a more specific phone number.');
            return;
          }
          const exactName = this.normalizeName(name);
          const matching = candidates.filter((candidate) =>
            this.normalizeName(candidate.name) === exactName,
          );
          if (matching.length === 0) {
            this.notify('No matching existing Setora account was found. Check the full name and phone number.');
            return;
          }
          if (matching.length !== 1) {
            this.notify('More than one Setora account has that name. Enter the person\'s phone number to identify the correct account.');
            return;
          }

          const candidate = matching[0];
          const identity = candidate.emailHint
            ? `${candidate.name} (${candidate.emailHint})`
            : candidate.name;
          if (typeof window !== 'undefined' && !window.confirm(
            `Add the existing Setora account ${identity} as an employee?`,
          )) return;

          this.employeeSaved.emit({
            id: null,
            userId: candidate.userId,
            employmentRole,
            active,
            serviceIds,
          });
        },
        error: () => {
          this.lookupSubscription = null;
          this.resolvingCandidate.set(false);
          if (this.formModalOpen()) {
            this.notify('Could not search Setora accounts. Check your connection and try again.');
          }
        },
      });
  }

  private normalizeName(name: string): string {
    return name.trim().replace(/\s+/g, ' ').toLocaleLowerCase();
  }

  private notify(message: string): void {
    if (typeof window !== 'undefined') window.alert(message);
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

  showError(field: 'name' | 'role' | 'phone'): boolean {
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
