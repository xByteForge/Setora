import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  HostListener,
  computed,
  effect,
  inject,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { TranslocoModule, TranslocoService } from '@ngneat/transloco';
import { distinctUntilChanged, forkJoin, map, of, switchMap, tap, timer } from 'rxjs';
import {
  LucideArrowRightLeft,
  LucideBriefcase,
  LucideCalendar,
  LucideEye,
  LucideEyeOff,
  LucideStore,
  LucideTrash,
  LucideUsers,
} from '@lucide/angular';
import { Business } from '../../core/models/business.model';
import { BusinessDiscoveryService } from '../../core/services/business-discovery.service';
import { BusinessService } from '../../core/services/business.service';
import { ToastService } from '../../core/services/toast.service';
import { BusinessRegistrationComponent } from '../business-registration/business-registration.component';
import { AppointmentsComponent } from '../appointments/appointments.component';
import { BusinessServicesComponent } from './business-services/business-services.component';
import { BusinessEmployeesComponent } from './business-employees/business-employees.component';
import { BusinessTransferComponent } from './business-transfer/business-transfer.component';
import type {
  EmployeeSaveEvent,
  ManagedEmployee,
  ManagedService,
  ManagedServiceSaveEvent,
} from './business-management.model';
import type { ServiceType } from '../../core/models/service-type.model';
import { BusinessDetail } from '../../core/ui-models/business-detail.model';
import { ApiError } from '../../core/api/api-error.interceptor';
import { BusinessManagementApi } from '../../core/api/business-management.api';
import { ExistingUserEmployeeApi } from '../../core/api/existing-user-employee.api';
import type {
  ManagedEmployeeResponse,
  ManagedServiceResponse,
  SaveManagedServiceRequest,
} from '../../core/api/business-management.api';

function toManagedService(item: ManagedServiceResponse): ManagedService {
  return {
    id: item.id,
    name: item.name,
    description: item.description ?? '',
    price: item.price,
    durationMinutes: item.durationMinutes,
    active: item.active,
    paymentMethod: item.paymentMethod,
    type: item.type,
  };
}

function toManagedEmployee(item: ManagedEmployeeResponse): ManagedEmployee {
  return {
    id: item.id,
    userId: item.userId,
    name: item.name,
    email: item.email,
    phone: item.phoneNumber ?? '',
    role: item.employmentRole ?? '',
    active: item.active,
    serviceIds: item.serviceIds ?? [],
  };
}

export type EditBusinessTab = 'details' | 'appointments' | 'services' | 'employees' | 'transfer';

const VALID_TABS: readonly EditBusinessTab[] = [
  'details',
  'appointments',
  'services',
  'employees',
  'transfer',
];

@Component({
  selector: 'app-edit-business-details',
  standalone: true,
  imports: [
    TranslocoModule,
    LucideStore,
    LucideCalendar,
    LucideBriefcase,
    LucideEye,
    LucideEyeOff,
    LucideTrash,
    LucideUsers,
    LucideArrowRightLeft,
    BusinessRegistrationComponent,
    AppointmentsComponent,
    BusinessServicesComponent,
    BusinessEmployeesComponent,
    BusinessTransferComponent,
  ],
  templateUrl: './edit-business-details.component.html',
  styleUrl: './edit-business-details.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EditBusinessDetailsComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  private readonly businessService = inject(BusinessService);
  private readonly discoveryService = inject(BusinessDiscoveryService);
  private readonly toast = inject(ToastService);
  private readonly transloco = inject(TranslocoService);
  private readonly managementApi = inject(BusinessManagementApi);
  private readonly existingUserEmployeeApi = inject(ExistingUserEmployeeApi);
  private readonly servicesComponent = viewChild(BusinessServicesComponent);
  private readonly employeesComponent = viewChild(BusinessEmployeesComponent);

  private readonly routeId = toSignal(
    this.route.paramMap.pipe(
      map((p) => Number(p.get('id'))),
      distinctUntilChanged(),
    ),
    { initialValue: NaN },
  );

  private readonly queryTab = toSignal(this.route.queryParamMap.pipe(map((p) => p.get('tab'))), {
    initialValue: null,
  });

  readonly activeTab = signal<EditBusinessTab>('details');
  readonly detailsStatus = signal<'form' | 'pending' | 'success'>('form');

  readonly business = signal<BusinessDetail | null>(null);
  readonly loading = signal(true);
  readonly error = signal<string | null>(null);

  readonly businessName = computed(() => this.business()?.name ?? '');
  readonly serviceBusinessReady = computed(() => this.business()?.id === this.routeId());

  readonly confirmingDeleteBusiness = signal(false);
  readonly deleteConfirmName = signal('');
  readonly deletePassword = signal('');
  readonly showDeletePassword = signal(false);
  readonly deletingBusiness = signal(false);
  readonly deleteBusinessError = signal<string | null>(null);
  readonly canConfirmDeleteBusiness = computed(() => {
    const expected = this.businessName().trim();
    return (
      expected.length > 0 &&
      this.deleteConfirmName().trim() === expected &&
      this.deletePassword().trim().length > 0
    );
  });

  readonly services = signal<ManagedService[]>([]);
  readonly servicePageItems = signal<ManagedService[]>([]);
  readonly serviceTypes = signal<ServiceType[]>([]);
  readonly serviceTypesLoading = signal(false);
  readonly servicePage = signal(1);
  readonly servicePageSize = signal(4);
  readonly serviceTotal = signal(0);
  readonly servicesLoading = signal(true);
  readonly servicesLoadError = signal<string | null>(null);
  readonly serviceMutationPending = signal(false);
  readonly serviceMutationError = signal<string | null>(null);
  private readonly serviceRefreshCounter = signal(0);
  private readonly serviceTypesRefreshCounter = signal(0);
  private loadedServiceBusinessId: number | null = null;

  readonly employees = signal<ManagedEmployee[]>([]);
  readonly employeePage = signal(1);
  readonly employeePageSize = signal(3);
  readonly employeeTotal = signal(0);
  readonly employeesLoading = signal(true);
  readonly employeesLoadError = signal<string | null>(null);
  readonly employeeMutationPending = signal(false);
  readonly employeeMutationError = signal<string | null>(null);
  private readonly employeeRefreshCounter = signal(0);
  private loadedEmployeeBusinessId: number | null = null;

  constructor() {
    effect((onCleanup) => {
      const id = this.routeId();

      if (!Number.isInteger(id) || id <= 0) {
        this.business.set(null);
        this.loading.set(false);
        this.error.set('Invalid business identifier.');
        return;
      }

      this.loading.set(true);
      this.error.set(null);

      const sub = this.businessService.getById(id).subscribe({
        next: (detail) => {
          this.business.set(detail);
          this.businessService.setCurrent(detail);
          this.loading.set(false);
        },
        error: () => {
          this.business.set(null);
          this.error.set('Failed to load business details.');
          this.loading.set(false);
        },
      });

      onCleanup(() => sub.unsubscribe());
    });

    effect(() => {
      this.routeId();
      untracked(() => {
        this.servicePage.set(1);
        this.serviceMutationPending.set(false);
        this.serviceMutationError.set(null);
        this.confirmingDeleteBusiness.set(false);
        this.deleteConfirmName.set('');
        this.deletePassword.set('');
        this.showDeletePassword.set(false);
        this.deletingBusiness.set(false);
        this.deleteBusinessError.set(null);
      });
    });

    effect(() => {
      this.routeId();
      untracked(() => {
        this.employeePage.set(1);
        this.employeeMutationPending.set(false);
        this.employeeMutationError.set(null);
      });
    });

    effect((onCleanup) => {
      const biz = this.business();
      this.serviceTypesRefreshCounter();

      if (!biz) {
        this.serviceTypes.set([]);
        this.serviceTypesLoading.set(false);
        return;
      }

      const categoryId = biz.category?.id ?? null;
      this.serviceTypesLoading.set(true);

      const sub = this.managementApi.getServiceTypes(categoryId).subscribe({
        next: (types) => {
          this.serviceTypes.set(types);
          this.serviceTypesLoading.set(false);
        },
        error: () => {
          this.serviceTypes.set([]);
          this.serviceTypesLoading.set(false);
        },
      });

      onCleanup(() => sub.unsubscribe());
    });

    effect((onCleanup) => {
      const businessId = this.routeId();
      const page = this.servicePage();
      const size = this.servicePageSize();
      this.serviceRefreshCounter();

      if (!Number.isInteger(businessId) || businessId <= 0) {
        this.services.set([]);
        this.servicePageItems.set([]);
        this.serviceTotal.set(0);
        this.servicesLoading.set(false);
        this.servicesLoadError.set('Invalid business identifier.');
        return;
      }

      if (this.loadedServiceBusinessId !== businessId) {
        this.loadedServiceBusinessId = businessId;
        this.services.set([]);
        this.servicePageItems.set([]);
        this.serviceTotal.set(0);
      }

      this.servicesLoading.set(true);
      this.servicesLoadError.set(null);

      const sub = forkJoin({
        all: this.managementApi.getAllServices(businessId),
        page: this.managementApi.getServicesPage(businessId, page - 1, size),
      }).subscribe({
        next: ({ all, page: result }) => {
          const lastPage = Math.max(1, Math.ceil(result.totalElements / size));
          if (page > lastPage) {
            this.servicePage.set(lastPage);
            return;
          }

          this.services.set(all.map(toManagedService));
          this.servicePageItems.set(result.content.map(toManagedService));
          this.serviceTotal.set(result.totalElements);
          this.servicesLoading.set(false);
        },
        error: (error: unknown) => {
          this.servicePageItems.set([]);
          this.servicesLoadError.set(this.serviceErrorMessage(error, 'Failed to load services.'));
          this.servicesLoading.set(false);
        },
      });

      onCleanup(() => sub.unsubscribe());
    });

    effect((onCleanup) => {
      const biz = this.business();
      this.serviceTypesRefreshCounter();

      if (!biz) {
        this.serviceTypes.set([]);
        this.serviceTypesLoading.set(false);
        return;
      }

      const categoryId = biz.category?.id ?? null;
      this.serviceTypesLoading.set(true);

      const sub = this.managementApi.getServiceTypes(categoryId).subscribe({
        next: (types) => {
          this.serviceTypes.set(types);
          this.serviceTypesLoading.set(false);
        },
        error: () => {
          this.serviceTypes.set([]);
          this.serviceTypesLoading.set(false);
        },
      });

      onCleanup(() => sub.unsubscribe());
    });

    effect((onCleanup) => {
      const businessId = this.routeId();
      const page = this.employeePage();
      const size = this.employeePageSize();
      this.employeeRefreshCounter();

      if (!Number.isInteger(businessId) || businessId <= 0) {
        this.employees.set([]);
        this.employeeTotal.set(0);
        this.employeesLoading.set(false);
        this.employeesLoadError.set('Invalid business identifier.');
        return;
      }

      if (this.loadedEmployeeBusinessId !== businessId) {
        this.loadedEmployeeBusinessId = businessId;
        this.employees.set([]);
        this.employeeTotal.set(0);
      }

      this.employeesLoading.set(true);
      this.employeesLoadError.set(null);

      const sub = this.managementApi.getEmployeesPage(businessId, page - 1, size).subscribe({
        next: (result) => {
          const lastPage = Math.max(1, Math.ceil(result.totalElements / size));
          if (page > lastPage) {
            this.employeePage.set(lastPage);
            return;
          }

          this.employees.set(result.content.map(toManagedEmployee));
          this.employeeTotal.set(result.totalElements);
          this.employeesLoading.set(false);
        },
        error: (error: unknown) => {
          this.employees.set([]);
          this.employeesLoadError.set(
            this.employeeErrorMessage(error, 'Failed to load employees.'),
          );
          this.employeesLoading.set(false);
        },
      });

      onCleanup(() => sub.unsubscribe());
    });

    effect(() => {
      const tab = this.queryTab();
      if (tab && (VALID_TABS as readonly string[]).includes(tab)) {
        untracked(() => this.activeTab.set(tab as EditBusinessTab));
      }
    });
  }

  selectTab(tab: EditBusinessTab): void {
    this.activeTab.set(tab);
    this.detailsStatus.set('form');
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { tab },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  onBusinessSaved(payload: Omit<Business, 'id' | 'ownerId' | 'createdAt'>): void {
    const biz = this.business();
    if (!biz) return;

    this.business.set({ ...biz, ...payload });
    this.businessService.updateOwnedBusiness(biz.id, payload);
  }

  startDeleteBusiness(): void {
    this.confirmingDeleteBusiness.set(true);
    this.deleteConfirmName.set('');
    this.deletePassword.set('');
    this.showDeletePassword.set(false);
    this.deleteBusinessError.set(null);
  }

  cancelDeleteBusiness(): void {
    if (this.deletingBusiness()) return;
    this.confirmingDeleteBusiness.set(false);
    this.deleteConfirmName.set('');
    this.deletePassword.set('');
    this.showDeletePassword.set(false);
    this.deleteBusinessError.set(null);
  }

  @HostListener('document:keydown.escape')
  onEscape(): void {
    if (this.confirmingDeleteBusiness()) {
      this.cancelDeleteBusiness();
    }
  }

  onDeleteConfirmInput(event: Event): void {
    this.deleteConfirmName.set((event.target as HTMLInputElement).value);
    this.deleteBusinessError.set(null);
  }

  onDeletePasswordInput(event: Event): void {
    this.deletePassword.set((event.target as HTMLInputElement).value);
    this.deleteBusinessError.set(null);
  }

  toggleDeletePasswordVisibility(): void {
    this.showDeletePassword.update((v) => !v);
  }

  confirmDeleteBusiness(): void {
    const biz = this.business();
    if (!biz || this.deletingBusiness() || !this.canConfirmDeleteBusiness()) return;

    this.deletingBusiness.set(true);
    this.deleteBusinessError.set(null);

    forkJoin([this.businessService.deleteBusiness(biz.id, this.deletePassword()), timer(900)])
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: () => {
          this.deletingBusiness.set(false);
          this.confirmingDeleteBusiness.set(false);
          this.discoveryService.refresh();
          this.toast.show('EDIT_BUSINESS.DELETE.SUCCESS_TOAST');
          void this.router.navigate(['/my-businesses']);
        },
        error: (error: unknown) => {
          this.deletingBusiness.set(false);
          this.deleteBusinessError.set(this.deleteBusinessErrorMessage(error));
        },
      });
  }

  private deleteBusinessErrorMessage(error: unknown): string {
    const fallback = this.transloco.translate('EDIT_BUSINESS.DELETE.ERROR_FALLBACK');
    if (!(error instanceof ApiError)) return fallback;
    if (error.status === 401)
      return this.transloco.translate('EDIT_BUSINESS.DELETE.ERROR_UNAUTHORIZED');
    if (error.status === 403)
      return this.transloco.translate('EDIT_BUSINESS.DELETE.ERROR_FORBIDDEN');
    if (error.status === 404)
      return this.transloco.translate('EDIT_BUSINESS.DELETE.ERROR_NOT_FOUND');
    return error.message.startsWith('ERRORS.') ? fallback : error.message;
  }

  onServicePageChanged(page: number): void {
    if (Number.isInteger(page) && page >= 1) this.servicePage.set(page);
  }

  onServicePageSizeChanged(size: number): void {
    if (!Number.isInteger(size) || size <= 0) return;
    this.servicePageSize.set(size);
    this.servicePage.set(1);
  }

  clearServiceMutationError(): void {
    this.serviceMutationError.set(null);
  }

  onServiceSaved(event: ManagedServiceSaveEvent): void {
    if (this.serviceMutationPending()) return;

    const businessId = this.routeId();
    if (!Number.isInteger(businessId) || businessId <= 0) return;

    const request: SaveManagedServiceRequest = {
      name: event.data.name,
      description: event.data.description || null,
      price: event.data.price,
      durationMinutes: event.data.durationMinutes,
      active: event.data.active,
      paymentMethod: event.data.paymentMethod,
      serviceTypeId: event.data.serviceTypeId,
      serviceTypeName: event.data.serviceTypeName,
    };

    this.serviceMutationPending.set(true);
    this.serviceMutationError.set(null);

    const save$ =
      event.id === null
        ? this.managementApi.createService(businessId, request)
        : this.managementApi.updateService(businessId, event.id, request);

    save$.subscribe({
      next: () => {
        if (this.routeId() !== businessId) return;
        this.serviceMutationPending.set(false);
        this.servicesComponent()?.closeFormModal(true);
        if (event.id === null) this.servicePage.set(1);
        this.serviceRefreshCounter.update((value) => value + 1);
        if (request.serviceTypeName) {
          this.serviceTypesRefreshCounter.update((value) => value + 1);
        }
        this.discoveryService.refresh();
      },
      error: (error: unknown) => {
        if (this.routeId() !== businessId) return;
        this.serviceMutationPending.set(false);
        this.serviceMutationError.set(this.serviceErrorMessage(error, 'Failed to save service.'));
      },
    });
  }

  onServiceDeleted(id: number): void {
    if (this.serviceMutationPending()) return;
    const businessId = this.routeId();
    if (!Number.isInteger(businessId) || businessId <= 0) return;

    this.serviceMutationPending.set(true);
    this.serviceMutationError.set(null);

    this.managementApi.deleteService(businessId, id).subscribe({
      next: () => {
        if (this.routeId() !== businessId) return;
        this.serviceMutationPending.set(false);
        this.servicesComponent()?.closeDeleteModal(true);

        const remaining = Math.max(0, this.serviceTotal() - 1);
        const lastPage = Math.max(1, Math.ceil(remaining / this.servicePageSize()));
        if (this.servicePage() > lastPage) this.servicePage.set(lastPage);
        this.serviceRefreshCounter.update((value) => value + 1);
        this.discoveryService.refresh();
      },
      error: (error: unknown) => {
        if (this.routeId() !== businessId) return;
        this.serviceMutationPending.set(false);
        this.serviceMutationError.set(this.serviceErrorMessage(error, 'Failed to delete service.'));
      },
    });
  }

  private serviceErrorMessage(error: unknown, fallback: string): string {
    if (!(error instanceof ApiError)) return fallback;
    if (error.status === 401) return 'Your session has expired. Please sign in again.';
    if (error.status === 403) return 'You are not allowed to manage this business.';
    if (error.status === 404) return 'The requested business or service was not found.';
    return error.message.startsWith('ERRORS.') ? fallback : error.message;
  }

  onEmployeePageChanged(page: number): void {
    if (Number.isInteger(page) && page >= 1) this.employeePage.set(page);
  }

  onEmployeePageSizeChanged(size: number): void {
    if (!Number.isInteger(size) || size <= 0) return;
    this.employeePageSize.set(size);
    this.employeePage.set(1);
  }

  reloadEmployees(): void {
    this.employeeRefreshCounter.update((value) => value + 1);
  }

  clearEmployeeMutationError(): void {
    this.employeeMutationError.set(null);
  }

  private sameServiceIds(left: number[], right: number[]): boolean {
    return left.length === right.length && left.every((id) => right.includes(id));
  }

  onEmployeeSaved(event: EmployeeSaveEvent): void {
    if (this.employeeMutationPending()) return;
    const businessId = this.routeId();
    if (!Number.isInteger(businessId) || businessId <= 0) return;

    this.employeeMutationPending.set(true);
    this.employeeMutationError.set(null);

    if (event.id === null) {
      let createdId: number | null = null;
      let initialChangesCompleted = false;

      this.existingUserEmployeeApi
        .linkExistingUser(businessId, event.userId, event.employmentRole)
        .pipe(
          tap((created) => {
            createdId = created.id;
            if (this.routeId() === businessId) {
              this.employeesComponent()?.markCreated(toManagedEmployee(created));
            }
          }),
          switchMap((created) =>
            event.active
              ? of(created)
              : this.managementApi.updateEmployee(businessId, created.id, { active: false }),
          ),
          tap(() => {
            initialChangesCompleted = true;
          }),
          switchMap((saved) =>
            event.serviceIds.length === 0
              ? of(saved)
              : this.managementApi.updateEmployeeServices(businessId, saved.id, event.serviceIds),
          ),
        )
        .subscribe({
          next: () => {
            if (this.routeId() !== businessId) return;
            this.employeeMutationPending.set(false);
            this.employeesComponent()?.closeFormModal(true);
            this.employeePage.set(1);
            this.reloadEmployees();
          },
          error: (error: unknown) => {
            if (this.routeId() !== businessId) return;
            this.employeeMutationPending.set(false);
            const message = this.employeeErrorMessage(error, 'Failed to save employee.');
            if (createdId !== null) {
              const phase = initialChangesCompleted ? 'service assignment' : 'activation';
              this.employeeMutationError.set(
                `Employee was linked to the existing account, but ${phase} failed. Retry Save to finish without creating a duplicate. ${message}`,
              );
              this.reloadEmployees();
            } else {
              this.employeeMutationError.set(message);
            }
          },
        });
      return;
    }

    const employeeId = event.id;
    const previous = this.employees().find((employee) => employee.id === employeeId);
    const needsAssignments =
      !previous || !this.sameServiceIds(previous.serviceIds, event.serviceIds);
    let employeeDetailsSaved = false;

    this.managementApi
      .updateEmployee(businessId, employeeId, {
        employmentRole: event.employmentRole,
        active: event.active,
      })
      .pipe(
        tap(() => {
          employeeDetailsSaved = true;
        }),
        switchMap((saved) =>
          needsAssignments
            ? this.managementApi.updateEmployeeServices(businessId, employeeId, event.serviceIds)
            : of(saved),
        ),
      )
      .subscribe({
        next: () => {
          if (this.routeId() !== businessId) return;
          this.employeeMutationPending.set(false);
          this.employeesComponent()?.closeFormModal(true);
          this.reloadEmployees();
        },
        error: (error: unknown) => {
          if (this.routeId() !== businessId) return;
          this.employeeMutationPending.set(false);
          const message = this.employeeErrorMessage(error, 'Failed to update employee.');
          this.employeeMutationError.set(
            employeeDetailsSaved
              ? `Employee role/status was saved, but service assignment failed. Retry Save. ${message}`
              : message,
          );
          if (employeeDetailsSaved) this.reloadEmployees();
        },
      });
  }

  onEmployeeRemoved(employeeId: number): void {
    if (this.employeeMutationPending()) return;
    const businessId = this.routeId();
    if (!Number.isInteger(businessId) || businessId <= 0) return;

    this.employeeMutationPending.set(true);
    this.employeeMutationError.set(null);

    this.managementApi.deleteEmployee(businessId, employeeId).subscribe({
      next: () => {
        if (this.routeId() !== businessId) return;
        this.employeeMutationPending.set(false);
        this.employeesComponent()?.closeRemoveModal(true);
        const remaining = Math.max(0, this.employeeTotal() - 1);
        const lastPage = Math.max(1, Math.ceil(remaining / this.employeePageSize()));
        if (this.employeePage() > lastPage) this.employeePage.set(lastPage);
        this.reloadEmployees();
      },
      error: (error: unknown) => {
        if (this.routeId() !== businessId) return;
        this.employeeMutationPending.set(false);
        this.employeeMutationError.set(
          this.employeeErrorMessage(error, 'Failed to remove employee.'),
        );
      },
    });
  }

  private employeeErrorMessage(error: unknown, fallback: string): string {
    if (!(error instanceof ApiError)) return fallback;
    if (error.status === 401) return 'Your session has expired. Please sign in again.';
    if (error.status === 403) return 'You are not allowed to manage this business.';
    if (error.status === 404) return 'The requested business or employee was not found.';
    return error.message.startsWith('ERRORS.') ? fallback : error.message;
  }
}
