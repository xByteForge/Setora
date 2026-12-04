import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  signal,
  untracked,
} from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { TranslocoModule } from '@ngneat/transloco';
import { distinctUntilChanged, map } from 'rxjs';
import { LucideBriefcase, LucideCalendar, LucideStore, LucideUsers } from '@lucide/angular';
import { Business } from '../../core/models/business.model';
import { BusinessService } from '../../core/services/business.service';
import { BusinessRegistrationComponent } from '../business-registration/business-registration.component';
import { AppointmentsComponent } from '../appointments/appointments.component';
import { BusinessServicesComponent } from './business-services/business-services.component';
import { BusinessEmployeesComponent } from './business-employees/business-employees.component';
import {
  INITIAL_MANAGED_EMPLOYEES,
  INITIAL_MANAGED_SERVICES,
  ManagedEmployee,
  ManagedService,
} from './business-management.model';
import { BusinessDetail } from '../../core/ui-models/business-detail.model';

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

  readonly services = signal<ManagedService[]>(INITIAL_MANAGED_SERVICES);
  readonly employees = signal<ManagedEmployee[]>(INITIAL_MANAGED_EMPLOYEES);

  private nextServiceId = INITIAL_MANAGED_SERVICES.length + 1;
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

  onServiceSaved(event: { id: number | null; data: Omit<ManagedService, 'id'> }): void {
    if (event.id === null) {
      const created: ManagedService = { id: this.nextServiceId++, ...event.data };
      this.services.update((list) => [created, ...list]);
    } else {
      this.services.update((list) =>
        list.map((s) => (s.id === event.id ? { ...s, ...event.data } : s)),
      );
    }
  }

  onServiceDeleted(id: number): void {
    this.services.update((list) => list.filter((s) => s.id !== id));
    this.employees.update((list) =>
      list.map((emp) => {
        if (!emp.serviceIds.includes(id)) return emp;
        const nextPrices = { ...emp.servicePrices };
        delete nextPrices[id];
        return {
          ...emp,
          serviceIds: emp.serviceIds.filter((sId) => sId !== id),
          servicePrices: nextPrices,
        };
      }),
    );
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
