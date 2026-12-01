import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  HostListener,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { filter, map, startWith } from 'rxjs';
import { TranslocoDirective, TranslocoService } from '@ngneat/transloco';
import {
  LucideArrowLeft,
  LucideBell,
  LucideChevronRight,
  LucideLogOut,
  LucideMoon,
  LucideSun,
} from '@lucide/angular';
import { ThemeService } from '../../services/theme.service';
import { BusinessService } from '../../services/business.service';
import { MobileMenuService } from '../../services/mobile-menu.service';
import { UniversalSearchComponent } from '../universal-search/universal-search.component';
import { AuthService } from '../../services/auth.service';
import { ConfirmModalComponent } from '../confirm-modal/confirm-modal.component';
import { BreadcrumbService } from '../../services/breadcrumb.service';
import { UserService } from '../../services/user.service';

export interface Breadcrumb {
  label?: string; // text brut (ex: numele business-ului)
  labelKey?: string; // cheie Transloco (ex: 'NAV.APPOINTMENTS')
  url?: string;
}

@Component({
  selector: 'app-topbar',
  standalone: true,
  imports: [
    RouterLink,
    TranslocoDirective,
    LucideArrowLeft,
    LucideSun,
    LucideMoon,
    LucideBell,
    LucideChevronRight,
    UniversalSearchComponent,
    LucideLogOut,
    ConfirmModalComponent,
  ],
  templateUrl: './topbar.component.html',
  styleUrl: './topbar.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TopbarComponent {
  readonly theme = inject(ThemeService);
  readonly menu = inject(MobileMenuService);
  private readonly transloco = inject(TranslocoService);
  private readonly businessService = inject(BusinessService);
  private readonly router = inject(Router);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  readonly auth = inject(AuthService);

  readonly hideSidebar = input(false);

  readonly backUrl = input<string | null>(null);
  readonly backLabelKey = input<string | null>(null);
  readonly businessName = input<string | null>(null);

  readonly unreadCount = input(0);
  readonly notificationsClicked = output<void>();

  readonly searchInput = viewChild<ElementRef<HTMLInputElement>>('q');

  // paginile din rutele active, recalculate la fiecare navigare
  private readonly routeCrumbs = toSignal(
    this.router.events.pipe(
      filter((e) => e instanceof NavigationEnd),
      startWith(null),
      map(() => this.buildCrumbs()),
    ),
    { initialValue: [] as Breadcrumb[] },
  );


  private readonly users = inject(UserService);
  private readonly crumbs = inject(BreadcrumbService);

  protected readonly items = computed<Breadcrumb[]>(() => {
    const override = this.crumbs.override();
    if (override) return override;

    const username = this.users.currentUser()?.username;
    return [
      ...(username ? [{ label: username, url: '/settings' }] : []),
      ...this.routeCrumbs(),
    ];
  });

  readonly languages = ['ro', 'en'];
  readonly langMenuOpen = signal(false);
  readonly activeLang = signal(this.transloco.getActiveLang());

  readonly logoutConfirmOpen = signal(false);

  confirmLogout(): void {
    this.logoutConfirmOpen.set(false);
    this.auth.logout();
  }

  private buildCrumbs(): Breadcrumb[] {
    const crumbs: Breadcrumb[] = [];
    let snapshot = this.router.routerState.snapshot.root;
    let url = '';

    while (snapshot.firstChild) {
      snapshot = snapshot.firstChild;
      const segment = snapshot.url.map((s) => s.path).join('/');
      if (segment) url += '/' + segment;

      const key = snapshot.data['breadcrumb'] as string | undefined;
      if (key) crumbs.push({ labelKey: key, url });
    }
    return crumbs;
  }

  setLang(lang: string): void {
    this.transloco.setActiveLang(lang);
    this.activeLang.set(lang);
    this.langMenuOpen.set(false);
  }

  @HostListener('document:click', ['$event'])
  onDocClick(e: MouseEvent): void {
    if (!this.host.nativeElement.contains(e.target as Node)) {
      this.langMenuOpen.set(false);
    }
  }

  @HostListener('document:keydown.escape')
  onEsc(): void {
    this.langMenuOpen.set(false);
  }
}
