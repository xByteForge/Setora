import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  HostListener,
  inject,
  signal,
} from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { filter, map, startWith } from 'rxjs';
import { TranslocoModule } from '@ngneat/transloco';
import { ThemeService } from '../../services/theme.service';
import { MobileMenuService } from '../../services/mobile-menu.service';
import { UserService } from '../../services/user.service';
import { AuthService } from '../../services/auth.service';
import { BusinessService } from '../../services/business.service';
import { UserRole } from '../../models/enums/user-role.model';
import { ConfirmModalComponent } from '../confirm-modal/confirm-modal.component';
import { AuthPromptService } from '../../services/auth-prompt.service';

interface GuestNavItem {
  labelKey: string;
  iconClass: string;
  reasonKey: string;
}

interface NavItem {
  path: string;
  labelKey: string;
  iconClass: string;
  badge?: number;
  roles?: UserRole[];
  userScoped?: boolean;
  requiresBusiness?: boolean;
}

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, TranslocoModule, ConfirmModalComponent],
  templateUrl: './sidebar.component.html',
  styleUrl: './sidebar.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SidebarComponent {
  readonly menu = inject(MobileMenuService);
  readonly theme = inject(ThemeService);
  private readonly userService = inject(UserService);
  private readonly businessService = inject(BusinessService);
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly authPrompt = inject(AuthPromptService);

  readonly confirmingLogout = signal(false);

  protected readonly currentUrl = toSignal(
    this.router.events.pipe(
      filter((e): e is NavigationEnd => e instanceof NavigationEnd),
      map(() => this.router.url),
      startWith(this.router.url),
    ),
    { initialValue: this.router.url },
  );

  readonly isProfileTabActive = computed(() => {
    const urlTree = this.router.parseUrl(this.currentUrl());
    const path = urlTree.root.children['primary']?.segments.map((s) => s.path).join('/') ?? '';
    return path === 'settings' && urlTree.queryParams['tab'] === 'profile';
  });

  readonly isSettingsTabActive = computed(() => {
    const urlTree = this.router.parseUrl(this.currentUrl());
    const path = urlTree.root.children['primary']?.segments.map((s) => s.path).join('/') ?? '';
    return path === 'settings' && urlTree.queryParams['tab'] !== 'profile';
  });

  readonly avatarFailed = signal(false);
  readonly showAvatarImage = computed(() => !!this.userAvatarUrl() && !this.avatarFailed());

  readonly currentUser = this.userService.currentUser;
  readonly userAvatarUrl = this.userService.avatarUrl;

  constructor() {
    effect(() => {
      this.userAvatarUrl();
      this.avatarFailed.set(false);
    });

    effect((onCleanup) => {
      const uid = this.currentUser()?.id ?? null;
      const refreshTrigger = this.businessService.ownedRefreshTrigger();
      const sub = this.businessService.ensureOwnedStatus(uid, refreshTrigger > 0).subscribe();
      onCleanup(() => sub.unsubscribe());
    });
  }

  readonly userName = computed(() => {
    const u = this.currentUser();
    return u ? `${u.firstName} ${u.lastName}` : '';
  });

  readonly userInitials = computed(() => {
    const u = this.currentUser();
    if (!u) return '';
    return `${u.firstName?.charAt(0) ?? ''}${u.lastName?.charAt(0) ?? ''}`.toUpperCase();
  });

  readonly isOwner = computed(() => this.userService.role() === 'ADMIN');

  navItems: NavItem[] = [
    // Vizibile pentru orice utilizator logat
    {
      path: '/discover',
      labelKey: 'NAV.DISCOVER',
      iconClass: 'fa-regular fa-compass',
      roles: ['ADMIN', 'EMPLOYEE', 'CLIENT'],
    },
    {
      path: '/appointments',
      labelKey: 'NAV.APPOINTMENTS',
      iconClass: 'fa-regular fa-calendar',
      roles: ['ADMIN', 'EMPLOYEE', 'CLIENT'],
      requiresBusiness: true,
    },
    {
      path: '/my-businesses',
      labelKey: 'NAV.MY_BUSINESSES',
      iconClass: 'fa-solid fa-store',
      roles: ['ADMIN', 'EMPLOYEE', 'CLIENT'],
    },
    {
      path: '/users/:id/saved-businesses',
      labelKey: 'NAV.SAVED_BUSINESSES',
      iconClass: 'fa-regular fa-heart',
      roles: ['ADMIN', 'EMPLOYEE', 'CLIENT'],
      userScoped: true,
    },
    {
      path: '/action-history',
      labelKey: 'NAV.ACTION_HISTORY',
      iconClass: 'fa-solid fa-clock-rotate-left',
      roles: ['ADMIN', 'EMPLOYEE', 'CLIENT'],
    },
    {
      path: '/financials',
      labelKey: 'NAV.FINANCIALS',
      iconClass: 'fa-solid fa-chart-line',
      roles: ['ADMIN', 'EMPLOYEE', 'CLIENT'],
      requiresBusiness: true,
    },

    // Doar proprietarul (ADMIN)
    {
      path: '/services',
      labelKey: 'NAV.SERVICES',
      iconClass: 'fa-solid fa-briefcase',
      roles: ['ADMIN'],
    },
    {
      path: '/employees',
      labelKey: 'NAV.EMPLOYEES',
      iconClass: 'fa-solid fa-users',
      roles: ['ADMIN'],
    },
    {
      path: '/clients',
      labelKey: 'NAV.CLIENTS',
      iconClass: 'fa-regular fa-id-card',
      roles: ['ADMIN'],
    },
    {
      path: '/locations',
      labelKey: 'NAV.LOCATIONS',
      iconClass: 'fa-solid fa-location-dot',
      roles: ['ADMIN'],
    },
    {
      path: '/working-hours',
      labelKey: 'NAV.WORKING_HOURS',
      iconClass: 'fa-regular fa-clock',
      roles: ['ADMIN'],
    },
  ];

  readonly visibleNavItems = computed(() => {
    const role = this.userService.role();
    const uid = this.currentUser()?.id;
    const hasBusiness = this.businessService.hasOwnedBusinesses();
    return this.navItems
      .filter((i) => !i.roles || (role !== null && i.roles.includes(role)))
      .filter((i) => !i.userScoped || uid != null)
      .filter((i) => !i.requiresBusiness || hasBusiness)
      .map((i) => (i.userScoped ? { ...i, path: i.path.replace(':id', String(uid)) } : i));
  });

  // Vizitatori nelogați: intrări blocate, care deschid fereastra de autentificare
  readonly guestLockedItems: GuestNavItem[] = [
    {
      labelKey: 'NAV.MY_BUSINESSES',
      iconClass: 'fa-solid fa-store',
      reasonKey: 'AUTH_PROMPT.REASON.MY_BUSINESSES',
    },
    {
      labelKey: 'NAV.SAVED_BUSINESSES',
      iconClass: 'fa-regular fa-heart',
      reasonKey: 'AUTH_PROMPT.REASON.SAVED',
    },
    {
      labelKey: 'NAV.NOTIFICATIONS',
      iconClass: 'fa-regular fa-bell',
      reasonKey: 'AUTH_PROMPT.REASON.NOTIFICATIONS',
    },
    {
      labelKey: 'NAV.ACTION_HISTORY',
      iconClass: 'fa-solid fa-clock-rotate-left',
      reasonKey: 'AUTH_PROMPT.REASON.ACTION_HISTORY',
    },
    {
      labelKey: 'NAV.SETTINGS',
      iconClass: 'fa-solid fa-gear',
      reasonKey: 'AUTH_PROMPT.REASON.SETTINGS',
    },
  ];

  openLocked(item: GuestNavItem): void {
    this.menu.close();
    this.authPrompt.require(item.reasonKey);
  }

  requestLogout(): void {
    this.confirmingLogout.set(true);
  }

  cancelLogout(): void {
    this.confirmingLogout.set(false);
  }

  confirmLogout(): void {
    this.confirmingLogout.set(false);
    this.menu.close();
    this.auth.logout();
  }

  @HostListener('document:keydown.escape')
  onEsc(): void {
    this.menu.close();
  }
}
