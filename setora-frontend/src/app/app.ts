import { Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterOutlet } from '@angular/router';
import { filter, map, startWith } from 'rxjs';
import { SidebarComponent } from './core/layout/sidebar/sidebar.component';
import { ThemeService } from './core/services/theme.service';
import { TopbarComponent } from './core/layout/topbar/topbar.component';
import { BusinessService } from './core/services/business.service';
import { CatalogService } from './core/services/catalog.service';
import { AuthService } from './core/services/auth.service';
import { ToastComponent } from './core/layout/toast/toast.component';
import { LanguageService } from './core/services/language.service';
import { AuthPromptModalComponent } from './core/layout/auth-prompt-modal/auth-prompt-modal.component';

@Component({
  imports: [
    RouterOutlet,
    SidebarComponent,
    TopbarComponent,
    ToastComponent,
    AuthPromptModalComponent,
  ],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {
  protected readonly title = signal('setora-frontend');
  private readonly themeService = inject(ThemeService);
  private readonly language = inject(LanguageService);
  private readonly businessService = inject(BusinessService);
  private readonly catalog = inject(CatalogService);
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  private readonly routeData = toSignal(
    this.router.events.pipe(
      filter((e) => e instanceof NavigationEnd),
      startWith(null),
      map(() => {
        let snapshot = this.router.routerState.snapshot.root;
        while (snapshot.firstChild) snapshot = snapshot.firstChild;
        return snapshot.data;
      }),
    ),
    { initialValue: {} as Record<string, unknown> },
  );

  protected readonly hideSidebar = computed(() => Boolean(this.routeData()['hideSidebar']));
  protected readonly isLanding = computed(() => Boolean(this.routeData()['isLanding']));
  protected readonly isPublicBrowsing = computed(() => Boolean(this.routeData()['publicBrowsing']));
  protected readonly topbarBackUrl = computed(
    () => (this.routeData()['topbarBackUrl'] as string | undefined) ?? null,
  );
  protected readonly topbarBackLabelKey = computed(
    () => (this.routeData()['topbarBackLabelKey'] as string | undefined) ?? null,
  );

  protected readonly topbarBusinessName = computed(() =>
    this.routeData()['topbarShowBusinessName']
      ? (this.businessService.current()?.name ?? '')
      : null,
  );

  constructor() {
    this.businessService.setCurrent(this.catalog.getBusiness());
  }
}
