import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  HostListener,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { filter, map, startWith } from 'rxjs';
import { TranslocoDirective, TranslocoService } from '@ngneat/transloco';
import {
  LucideArrowLeft,
  LucideArrowRight,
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
import { LanguageService } from '../../services/language.service';
import { NotificationPreviewComponent } from '../notification-preview/notification-preview.component';
import { NotificationService } from '../../services/notifcations.service';
import { AuthPromptService } from '../../services/auth-prompt.service';

export interface Breadcrumb {
  label?: string;
  labelKey?: string;
  url?: string;
}

@Component({
  selector: 'app-topbar',
  standalone: true,
  imports: [
    RouterLink,
    TranslocoDirective,
    LucideArrowLeft,
    LucideArrowRight,
    LucideSun,
    LucideMoon,
    LucideBell,
    LucideChevronRight,
    UniversalSearchComponent,
    LucideLogOut,
    ConfirmModalComponent,
    NotificationPreviewComponent,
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
  readonly notifications = inject(NotificationService);
  readonly authPrompt = inject(AuthPromptService);

  readonly hideSidebar = input(false);
  readonly isLanding = input(false);

  readonly backUrl = input<string | null>(null);
  readonly backLabelKey = input<string | null>(null);
  readonly businessName = input<string | null>(null);

  readonly searchInput = viewChild<ElementRef<HTMLInputElement>>('q');

  readonly language = inject(LanguageService);
  readonly languages = ['ro', 'en'] as const;
  readonly langMenuOpen = signal(false);

  readonly previewOpen = signal(false);

  readonly logoutConfirmOpen = signal(false);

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

    return [{ label: 'Setora' }, ...this.routeCrumbs()];
  });

  constructor() {
    effect(() => {
      if (this.auth.isAuthenticated()) {
        untracked(() => {
          this.notifications.refresh();
          this.notifications.connect();
        });
      } else {
        untracked(() => this.notifications.reset());
      }
    });
  }

  /** Pe paginile publice, după autentificare revenim pe pagina curentă. */
  guestReturnParams(): Record<string, string> {
    return this.isLanding() ? {} : { returnUrl: this.router.url };
  }

  togglePreview(): void {
    const open = !this.previewOpen();
    this.previewOpen.set(open);
    if (open) {
      this.notifications.refresh();
    }
  }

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
    this.language.setLang(lang);
    this.langMenuOpen.set(false);
  }

  @HostListener('document:click', ['$event'])
  onDocClick(e: MouseEvent): void {
    // Clicurile din interiorul topbar-ului (inclusiv din popover) nu închid nimic.
    if (!this.host.nativeElement.contains(e.target as Node)) {
      this.langMenuOpen.set(false);
      this.previewOpen.set(false);
    }
  }

  @HostListener('document:keydown.escape')
  onEsc(): void {
    this.langMenuOpen.set(false);
    this.previewOpen.set(false);
  }
}
