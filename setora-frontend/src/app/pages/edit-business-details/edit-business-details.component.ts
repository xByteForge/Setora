import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { TranslocoModule } from '@ngneat/transloco';
import { distinctUntilChanged, forkJoin, map } from 'rxjs';
import { LucideBriefcase, LucideCalendar, LucideStore, LucideUsers } from '@lucide/angular';
import { Business } from '../../core/models/business.model';
import { BusinessService } from '../../core/services/business.service';
import { BusinessRegistrationComponent } from '../business-registration/business-registration.component';
import { AppointmentsComponent } from '../appointments/appointments.component';
import { BusinessServicesComponent } from './business-services/business-services.component';
import { BusinessEmployeesComponent } from './business-employees/business-employees.component';
import {
  INITIAL_MANAGED_EMPLOYEES,
  ManagedEmployee,
  ManagedService,
} from './business-management.model';
import { BusinessDetail } from '../../core/ui-models/business-detail.model';
import { ApiError } from '../../core/api/api-error.interceptor';
import { BusinessManagementApi } from '../../core/api/business-management.api';
import type { ManagedServiceResponse, SaveManagedServiceRequest } from '../../core/api/business-management.api';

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

export type EditBusinessTab = 'details' | 'appointments' | 'services' | 'employees';

const VALID_TABS: readonly EditBusinessTab[] = ['details', 'appointments', 'services', 'employees'];

@Component({
  selector: 'app-edit-business-details',
  standalone: true,
  imports: [
    TranslocoModule,
    LucideStore,
    LucideCalendar,
    LucideBriefcase,
    LucideUsers,
    BusinessRegistrationComponent,
    AppointmentsComponent,
    BusinessServicesComponent,
    BusinessEmployeesComponent,
  ],
  templateUrl: './edit-business-details.component.html',
  styleUrl: './edit-business-details.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EditBusinessDetailsComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly businessService = inject(BusinessService);
  private readonly managementApi = inject(BusinessManagementApi);
  private readonly servicesComponent = viewChild(BusinessServicesComponent);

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

  readonly services = signal<ManagedService[]>([]);
  readonly servicePageItems = signal<ManagedService[]>([]);
  readonly servicePage = signal(1);
  readonly servicePageSize = signal(4);
  readonly serviceTotal = signal(0);
  readonly servicesLoading = signal(true);
  readonly servicesLoadError = signal<string | null>(null);
  readonly serviceMutationPending = signal(false);
  readonly serviceMutationError = signal<string | null>(null);
  private readonly serviceRefreshCounter = signal(0);
  private loadedServiceBusinessId: number | null = null;

  // TODOPetru fix for when you do employees
  readonly employees = signal<ManagedEmployee[]>(INITIAL_MANAGED_EMPLOYEES);
  private nextEmployeeId = INITIAL_MANAGED_EMPLOYEES.length + 1;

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
      });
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

  onServiceSaved(event: { id: number | null; data: Omit<ManagedService, 'id'> }): void {
    if (this.serviceMutationPending()) return;

    const businessId = this.routeId();
    if (!Number.isInteger(businessId) || businessId <= 0) return;

    const request: SaveManagedServiceRequest = {
      name: event.data.name,
      description: event.data.description || null,
      price: event.data.price,
      durationMinutes: event.data.durationMinutes,
      active: event.data.active ?? true,
      paymentMethod: event.data.paymentMethod ?? 'PHYSICAL',
    };

    this.serviceMutationPending.set(true);
    this.serviceMutationError.set(null);

    const save$ = event.id === null
      ? this.managementApi.createService(businessId, request)
      : this.managementApi.updateService(businessId, event.id, request);

    save$.subscribe({
      next: () => {
        if (this.routeId() !== businessId) return;
        this.serviceMutationPending.set(false);
        this.servicesComponent()?.closeFormModal(true);
        if (event.id === null) this.servicePage.set(1);
        this.serviceRefreshCounter.update((value) => value + 1);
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

  onEmployeeSaved(event: { id: number | null; data: Omit<ManagedEmployee, 'id'> }): void {
    if (event.id === null) {
      const created: ManagedEmployee = { id: this.nextEmployeeId++, ...event.data };
      this.employees.update((list) => [created, ...list]);
    } else {
      this.employees.update((list) =>
        list.map((e) => (e.id === event.id ? { ...e, ...event.data } : e)),
      );
    }
  }

  onEmployeeRemoved(id: number): void {
    this.employees.update((list) => list.filter((e) => e.id !== id));
  }
}

