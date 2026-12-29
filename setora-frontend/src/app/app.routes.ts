import { Routes } from '@angular/router';
import {
  authGuard,
  guestGuard,
  hasBusinessGuard,
  roleGuard,
  sessionReadyGuard,
} from './core/guards/auth.guard';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    canActivate: [guestGuard],
    data: {
      hideSidebar: true,
      isLanding: true,
    },
    loadComponent: () =>
      import('./pages/landing/landing.component').then((m) => m.LandingComponent),
  },
  {
    path: 'landing',
    data: {
      hideSidebar: true,
      isLanding: true,
    },
    loadComponent: () =>
      import('./pages/landing/landing.component').then((m) => m.LandingComponent),
  },

  // Doar pentru utilizatorii nelogați
  {
    path: 'login',
    canActivate: [guestGuard],
    loadComponent: () => import('./pages/auth/login/login.component').then((m) => m.LoginComponent),
  },
  {
    path: 'register',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('./pages/auth/register/register.component').then((m) => m.RegisterComponent),
  },

  // Public: navigare fără cont (acțiunile care cer cont deschid fereastra de autentificare)
  {
    path: 'discover',
    canActivate: [sessionReadyGuard],
    data: { breadcrumb: 'NAV.DISCOVER', publicBrowsing: true },
    loadComponent: () =>
      import('./pages/discover/discover.component').then((m) => m.DiscoverComponent),
  },

  // Pagina de detalii a businessului: /business/:id și /business/:id/:slug (link-ul din Distribuie)
  ...['business/:id', 'business/:id/:slug'].map((path) => ({
    path,
    canActivate: [sessionReadyGuard],
    data: { breadcrumb: 'BUSINESS_DETAIL.BREADCRUMB', publicBrowsing: true },
    loadComponent: () =>
      import('./pages/business-detail/business-detail.component').then(
        (m) => m.BusinessDetailComponent,
      ),
  })),

  // Necesită sesiune: creare business
  {
    path: 'register-business',
    canActivate: [authGuard],
    data: {
      breadcrumb: 'BUSINESS_REGISTRATION.TITLE',
      hideSidebar: true,
      topbarBackUrl: '/my-businesses',
      topbarBackLabelKey: 'BUSINESS_REGISTRATION.BACK_TO_BUSINESSES',
    },
    loadComponent: () =>
      import('./pages/business-registration/business-registration.component').then(
        (m) => m.BusinessRegistrationComponent,
      ),
  },
  {
    path: 'register-business/failed',
    canActivate: [authGuard],
    data: {
      breadcrumb: 'BUSINESS_REGISTRATION.STATUS.FAILED_TITLE',
      hideSidebar: true,
      topbarBackUrl: '/my-businesses',
      topbarBackLabelKey: 'BUSINESS_REGISTRATION.BACK_TO_BUSINESSES',
      operationMode: 'register',
    },
    loadComponent: () =>
      import('./pages/business-registration/business-operation-failed.component').then(
        (m) => m.BusinessOperationFailedComponent,
      ),
  },
  {
    path: 'edit-business/failed',
    canActivate: [authGuard],
    data: {
      breadcrumb: 'EDIT_BUSINESS.STATUS.FAILED_TITLE',
      hideSidebar: true,
      topbarBackUrl: '/my-businesses',
      topbarBackLabelKey: 'MY_BUSINESSES.BACK',
      operationMode: 'edit',
    },
    loadComponent: () =>
      import('./pages/business-registration/business-operation-failed.component').then(
        (m) => m.BusinessOperationFailedComponent,
      ),
  },

  // Necesită sesiune: orice rol (CLIENT, EMPLOYEE, ADMIN)
  {
    path: '',
    canActivate: [authGuard],
    children: [
      {
        path: 'appointments',
        canActivate: [hasBusinessGuard],
        data: { breadcrumb: 'NAV.APPOINTMENTS' },
        loadComponent: () =>
          import('./pages/appointments/appointments.component').then(
            (m) => m.AppointmentsComponent,
          ),
      },
      {
        path: 'my-businesses',
        data: { breadcrumb: 'NAV.MY_BUSINESSES' },
        loadComponent: () =>
          import('./pages/my-businesses/my-businesses.component').then(
            (m) => m.MyBusinessesComponent,
          ),
      },
      {
        path: 'edit-business-details/:id',
        data: {
          breadcrumb: 'MY_BUSINESSES.EDIT_TITLE',
          topbarBackUrl: '/my-businesses',
          topbarBackLabelKey: 'MY_BUSINESSES.BACK',
          topbarShowBusinessName: true,
        },
        loadComponent: () =>
          import('./pages/edit-business-details/edit-business-details.component').then(
            (m) => m.EditBusinessDetailsComponent,
          ),
      },
      {
        path: 'users/:userId/saved-businesses',
        data: { breadcrumb: 'NAV.SAVED_BUSINESSES' },
        loadComponent: () =>
          import('./pages/saved-businesses/saved-businesses.component').then(
            (m) => m.SavedBusinessesComponent,
          ),
      },
      {
        path: 'settings',
        data: { breadcrumb: 'NAV.SETTINGS' },
        loadComponent: () =>
          import('./pages/settings/settings.component').then((m) => m.SettingsComponent),
      },

      {
        path: 'action-history',
        data: { breadcrumb: 'NAV.ACTION_HISTORY' },
        loadComponent: () =>
          import('./pages/action-history/action-history.component').then(
            (m) => m.ActionHistoryComponent,
          ),
      },
      {
        path: 'financials',
        canActivate: [hasBusinessGuard],
        data: { breadcrumb: 'NAV.FINANCIALS' },
        loadComponent: () =>
          import('./pages/financials/financials.component').then((m) => m.FinancialsComponent),
      },
      {
        path: 'notifications',
        data: { breadcrumb: 'NAV.NOTIFICATIONS' },
        loadComponent: () =>
          import('./pages/notifications/notifications.component').then(
            (m) => m.NotificationsComponent,
          ),
      },
      {
        path: 'business-transfers/:id',
        data: { breadcrumb: 'BUSINESS_TRANSFERS.TITLE' },
        loadComponent: () =>
          import('./pages/business-transfers/business-transfers.component').then(
            (m) => m.BusinessTransfersComponent,
          ),
      },

      // Doar proprietarul (ADMIN)
      {
        path: '',
        canActivate: [roleGuard],
        data: { roles: ['ADMIN'] },
        children: [
          {
            path: 'services',
            data: { breadcrumb: 'NAV.SERVICES' },
            loadComponent: () =>
              import('./pages/services/services.component').then((m) => m.ServicesComponent),
          },
          {
            path: 'employees',
            data: { breadcrumb: 'NAV.EMPLOYEES' },
            loadComponent: () =>
              import('./pages/employees/employees.component').then((m) => m.EmployeesComponent),
          },
          {
            path: 'locations',
            data: { breadcrumb: 'NAV.LOCATIONS' },
            loadComponent: () =>
              import('./pages/locations/locations.component').then((m) => m.LocationsComponent),
          },
          {
            path: 'working-hours',
            data: { breadcrumb: 'NAV.WORKING_HOURS' },
            loadComponent: () =>
              import('./pages/working-hours/working-hours.component').then(
                (m) => m.WorkingHoursComponent,
              ),
          },
          {
            path: 'clients',
            data: { breadcrumb: 'NAV.CLIENTS' },
            loadComponent: () =>
              import('./pages/clients/clients.component').then((m) => m.ClientsComponent),
          },
        ],
      },
    ],
  },

  { path: '**', redirectTo: '' },
];
