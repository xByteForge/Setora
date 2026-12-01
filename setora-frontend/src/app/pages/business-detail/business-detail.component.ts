import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  effect,
  inject,
  signal,
} from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslocoModule } from '@ngneat/transloco';
import { catchError, EMPTY, forkJoin, map, switchMap, tap } from 'rxjs';
import { BusinessApi } from '../../core/api/business.api';
import { ReviewService } from '../../core/services/review.service';
import { BreadcrumbService } from '../../core/services/breadcrumb.service';
import { UserService } from '../../core/services/user.service';
import { BusinessDetail } from '../../core/ui-models/business-detail.model';
import {
  NewReview,
  Review,
  ReviewSummary,
  ServiceOffer,
  TeamMember,
} from '../../core/ui-models/business-detail-view.model';
import { FavoriteService } from '../../core/services/favourite.service';
import { BookingModalComponent } from './booking-modal/booking-modal.component';
import { BusinessGalleryComponent } from './business-gallery/business-gallery.component';
import { BusinessHeaderComponent } from './business-header/business-header.component';
import { BusinessInfoComponent } from './business-info/business-info.component';
import { BusinessReviewsComponent } from './business-reviews/business-reviews.component';
import { BusinessServicesComponent } from './business-services/business-services.component';
import { BusinessTeamComponent } from './business-team/business-team.component';
import { EmployeeServicesModalComponent } from './employee-services-modal/employee-services-modal.component';


@Component({
  selector: 'app-business-detail',
  standalone: true,
  imports: [
    TranslocoModule,
    BusinessHeaderComponent,
    BusinessGalleryComponent,
    BusinessServicesComponent,
    BusinessTeamComponent,
    BusinessInfoComponent,
    BusinessReviewsComponent,
    EmployeeServicesModalComponent,
    BookingModalComponent,
  ],
  templateUrl: './business-detail.component.html',
  styleUrl: './business-detail.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BusinessDetailComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  private readonly api = inject(BusinessApi);
  private readonly reviewService = inject(ReviewService);
  private readonly favorites = inject(FavoriteService);
  private readonly crumbs = inject(BreadcrumbService);
  private readonly users = inject(UserService);

  readonly loading = signal(true);
  readonly failed = signal(false);
  readonly business = signal<BusinessDetail | null>(null);
  readonly team = signal<TeamMember[]>([]);
  readonly summary = signal<ReviewSummary | null>(null);
  readonly reviews = signal<Review[]>([]);

  /** Angajatul al cărui listă de servicii e deschisă, sau null. */
  readonly selectedEmployee = signal<TeamMember | null>(null);
  /** Serviciul pentru care se confirmă programarea, sau null. */
  readonly selectedService = signal<ServiceOffer | null>(null);

  readonly photos = computed(() => this.business()?.photoUrls ?? []);
  readonly services = computed<ServiceOffer[]>(() =>
    (this.business()?.services ?? []).map(toServiceOffer),
  );

  constructor() {
    this.favorites.load().pipe(takeUntilDestroyed()).subscribe();

    // Username > Discover > Nume business
    effect(() => {
      const business = this.business();
      const user = this.users.currentUser();
      this.crumbs.set([
        { label: user?.username ?? '', url: '/settings' },
        { labelKey: 'NAV.DISCOVER', url: '/discover' },
        ...(business ? [{ label: business.name }] : []),
      ]);
    });
    this.destroyRef.onDestroy(() => this.crumbs.clear());

    this.route.paramMap
      .pipe(
        map((p) => Number(p.get('id'))),
        tap(() => {
          this.loading.set(true);
          this.failed.set(false);
          this.selectedEmployee.set(null);
          this.selectedService.set(null);
        }),
        switchMap((id) => this.loadAll(id)),
        takeUntilDestroyed(),
      )
      .subscribe();
  }

  onSubmitReview(input: NewReview): void {
    const id = this.business()?.id;
    if (id === undefined) return;

    this.reviewService
      .create(id, input)
      .pipe(
        switchMap(() => this.loadReviews(id)),
        catchError(() => EMPTY),
        takeUntilDestroyed(),
      )
      .subscribe();
  }

  private loadAll(id: number) {
    return forkJoin({
      business: this.api.getById(id),
      team: this.api.getTeam(id),
      summary: this.reviewService.getSummary(id),
      reviews: this.reviewService.getReviews(id),
    }).pipe(
      tap(({ business, team, summary, reviews }) => {
        this.business.set(business);
        this.team.set(team);
        this.summary.set(summary);
        this.reviews.set(reviews);
        this.loading.set(false);
      }),
      catchError(() => {
        this.failed.set(true);
        this.loading.set(false);
        return EMPTY;
      }),
    );
  }

  private loadReviews(id: number) {
    return forkJoin({
      summary: this.reviewService.getSummary(id),
      reviews: this.reviewService.getReviews(id),
    }).pipe(
      tap(({ summary, reviews }) => {
        this.summary.set(summary);
        this.reviews.set(reviews);
      }),
    );
  }
}

/** TODO: ajustează după ServiceResponseDto. Employees vine din backend, vezi lista de mai jos. */
function toServiceOffer(s: any): ServiceOffer {
  return {
    id: s.id,
    name: s.name,
    description: s.description ?? '',
    durationMinutes: s.durationMinutes ?? 0,
    price: s.price ?? 0,
    employees: (s.employees ?? []).map((e: any) => ({ id: e.id, name: e.name })),
  };
}