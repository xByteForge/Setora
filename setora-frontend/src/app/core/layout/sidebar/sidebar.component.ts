import { NavigationEnd, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { filter, map, startWith } from 'rxjs';
import { TranslocoModule } from '@ngneat/transloco';
import { ThemeService } from '../../services/theme.service';
import { MobileMenuService } from '../../services/mobile-menu.service';
import { UserService } from '../../services/user.service';
import { AuthService } from '../../services/auth.service';
import { UserRole } from '../../models/enums/user-role.model';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  HostListener,
  inject,
  signal,
} from '@angular/core';

interface NavItem {
  path: string;
  labelKey: string;
  iconClass: string;
  badge?: number;
  /** Rolurile care văd elementul. Lipsa listei înseamnă că îl văd toți. */
  roles?: UserRole[];
  userScoped?: boolean;
}

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, TranslocoModule],
  templateUrl: './sidebar.component.html',
  styleUrl: './sidebar.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SidebarComponent {
  readonly menu = inject(MobileMenuService);
  readonly theme = inject(ThemeService);
  private readonly userService = inject(UserService);
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  private readonly currentUrl = toSignal(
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

  businessName = 'Studio Armonia';
  businessSubtitle = 'Spațiu business · București';

  readonly currentUser = this.userService.currentUser;
  readonly userAvatarUrl = this.userService.avatarUrl;

  constructor() {
    effect(() => {
      this.userAvatarUrl();
      this.avatarFailed.set(false);
    });
  }

  readonly userName = computed(() => {
    const u = this.currentUser();
    return u ? `${u.firstName} ${u.lastName}` : '';
  });

  readonly userRole = computed(() => {
    switch (this.currentUser()?.role) {
      case 'ADMIN':
        return 'Administrator';
      case 'EMPLOYEE':
        return 'Employee';
      case 'CLIENT':
        return 'Client';
      default:
        return '';
    }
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
    return this.navItems
      .filter((i) => !i.roles || (role !== null && i.roles.includes(role)))
      .filter((i) => !i.userScoped || uid != null)
      .map((i) => (i.userScoped ? { ...i, path: i.path.replace(':id', String(uid)) } : i));
  });

  logout(): void {
    this.menu.close();
    this.auth.logout();
  }

  @HostListener('document:keydown.escape')
  onEsc(): void {
    this.menu.close();
  }
}
