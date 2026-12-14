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
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { TranslocoModule } from '@ngneat/transloco';
import { catchError, EMPTY, forkJoin, map, Observable, of, Subject, switchMap, tap } from 'rxjs';
import { BusinessApi } from '../../core/api/business.api';
import { ReviewApi } from '../../core/api/review.api';
import { FavoriteService } from '../../core/services/favourite.service';
import { BreadcrumbService } from '../../core/services/breadcrumb.service';
import { ReviewAvatarService } from '../../core/services/review-avatar.service';
import { UserService } from '../../core/services/user.service';
import { BusinessDetail } from '../../core/ui-models/business-detail.model';
import {
  NewReview,
  Review,
  ReviewPage,
  ReviewableBooking,
  ReviewSummary,
  ServiceOffer,
  ServiceResponse,
  TeamMember,
} from '../../core/ui-models/business-detail-view.model';
import { BusinessGalleryComponent } from './business-gallery/business-gallery.component';
import { BusinessHeaderComponent } from './business-header/business-header.component';
import { BusinessInfoComponent } from './business-info/business-info.component';
import { BusinessReviewsComponent } from './business-reviews/business-reviews.component';
import { BusinessServicesComponent } from './business-services/business-services.component';
import { BusinessTeamComponent } from './business-team/business-team.component';
import { EmployeeServicesModalComponent } from './employee-services-modal/employee-services-modal.component';
import { BookingModalComponent } from './booking-modal/booking-modal.component';
import { ToastService } from '../../core/services/toast.service';

interface ReviewData {
  summary: ReviewSummary;
  reviews: ReviewPage;
  bookings: ReviewableBooking[];
}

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
  private readonly reviewApi = inject(ReviewApi);
  private readonly avatars = inject(ReviewAvatarService);
  private readonly favorites = inject(FavoriteService);
  private readonly crumbs = inject(BreadcrumbService);
  private readonly users = inject(UserService);
  private readonly toast = inject(ToastService);

  readonly loading = signal(true);
  readonly failed = signal(false);
  readonly business = signal<BusinessDetail | null>(null);
  readonly team = signal<TeamMember[]>([]);
  readonly services = signal<ServiceOffer[]>([]);

  readonly summary = signal<ReviewSummary | null>(null);
  readonly reviews = signal<Review[]>([]);
  readonly reviewPage = signal<ReviewPage | null>(null);
  readonly loadingMore = signal(false);
  readonly bookings = signal<ReviewableBooking[]>([]);

  readonly selectedEmployee = signal<TeamMember | null>(null);
  readonly employeeServices = signal<ServiceOffer[]>([]);
  readonly employeeServicesLoading = signal(false);
  private readonly employeeSelection$ = new Subject<TeamMember | null>();

  readonly selectedService = signal<ServiceOffer | null>(null);
  readonly currentUserId = computed(() => this.users.currentUser()?.id ?? null);
  private readonly fromSaved = toSignal(
    this.route.queryParamMap.pipe(map((p) => p.get('from') === 'saved')),
    { initialValue: false },
  );

  readonly photos = computed(() => this.business()?.photoUrls ?? []);
  readonly hasMoreReviews = computed(() => {
    const page = this.reviewPage();
    return page !== null && page.number + 1 < page.totalPages;
  });

  constructor() {
    this.favorites.load().pipe(takeUntilDestroyed()).subscribe();

    effect(() => {
      const business = this.business();
      const fromSaved = this.fromSaved();
      const userId = this.currentUserId();

      const parentCrumb = fromSaved
        ? {
            labelKey: 'NAV.SAVED_BUSINESSES',
            ...(userId !== null ? { url: `/users/${userId}/saved-businesses` } : {}),
          }
        : { labelKey: 'NAV.DISCOVER', url: '/discover' };

      this.crumbs.set([
        { label: 'Setora' },
        parentCrumb,
        ...(business ? [{ label: business.name }] : []),
      ]);
    });

    this.destroyRef.onDestroy(() => this.crumbs.clear());
    this.destroyRef.onDestroy(() => this.avatars.release());

    this.employeeSelection$
      .pipe(
        tap((member) => {
          this.selectedEmployee.set(member);
          this.employeeServices.set([]);
          this.employeeServicesLoading.set(member !== null);
        }),
        switchMap((member) =>
          member === null
            ? EMPTY
            : this.api.getEmployeeServices(member.id).pipe(
                map((list) => list.filter((s) => s.active).map(toServiceOffer)),
                catchError(() => of([] as ServiceOffer[])),
                tap((services) => {
                  this.employeeServices.set(services);
                  this.employeeServicesLoading.set(false);
                }),
              ),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe();

    this.route.paramMap
      .pipe(
        map((p) => Number(p.get('id'))),
        tap(() => {
          this.loading.set(true);
          this.failed.set(false);
          this.employeeSelection$.next(null);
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

    this.reviewApi
      .create(id, input)
      .pipe(
        catchError((err) => {
          this.toast.show('BUSINESS_DETAIL.REVIEW_SUBMIT_ERROR');
          return EMPTY;
        }),
        switchMap(() => this.reviewData$(id)),
        tap((data) => {
          this.applyReviewData(data);
          this.toast.show('BUSINESS_DETAIL.REVIEW_SUBMITTED');
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe();
  }

  loadMoreReviews(): void {
    const current = this.reviewPage();
    const id = this.business()?.id;
    if (!current || id === undefined || this.loadingMore()) return;

    this.loadingMore.set(true);
    this.withAvatars(this.reviewApi.getReviews(id, current.number + 1))
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => {
          this.reviewPage.set(page);
          this.reviews.update((list) => [...list, ...page.content]);
          this.loadingMore.set(false);
        },
        error: () => this.loadingMore.set(false),
      });
  }

  openEmployee(member: TeamMember): void {
    this.employeeSelection$.next(member);
  }

  closeEmployee(): void {
    this.employeeSelection$.next(null);
  }

  private loadAll(id: number) {
    return forkJoin({
      business: this.api.getById(id),
      team: this.api.getTeam(id),
      services: this.api.getServices(id),
      reviewData: this.reviewData$(id),
    }).pipe(
      tap(({ business, team, services, reviewData }) => {
        this.business.set(business);
        this.team.set(team);
        this.services.set(services.filter((s) => s.active).map(toServiceOffer));
        this.applyReviewData(reviewData);
        this.loading.set(false);
      }),
      catchError(() => {
        this.failed.set(true);
        this.loading.set(false);
        return EMPTY;
      }),
    );
  }

  private reviewData$(id: number): Observable<ReviewData> {
    return forkJoin({
      summary: this.reviewApi.getSummary(id),
      reviews: this.withAvatars(this.reviewApi.getReviews(id, 0)),
      bookings: this.reviewApi.getUnreviewedBookings(id),
    });
  }

  private withAvatars(page$: Observable<ReviewPage>): Observable<ReviewPage> {
    return page$.pipe(
      switchMap((page) =>
        this.avatars.attach(page.content).pipe(map((content) => ({ ...page, content }))),
      ),
    );
  }

  private applyReviewData(data: ReviewData): void {
    this.summary.set(data.summary);
    this.reviewPage.set(data.reviews);
    this.reviews.set(data.reviews.content);
    this.bookings.set(data.bookings);
  }
}

function toServiceOffer(s: ServiceResponse): ServiceOffer {
  return {
    id: s.id,
    name: s.name,
    description: s.description ?? '',
    durationMinutes: s.durationMinutes,
    price: s.price,
  };
}
