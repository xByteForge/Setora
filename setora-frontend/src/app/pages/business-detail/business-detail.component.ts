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
import { AuthService } from '../../core/services/auth.service';
import { AuthPromptService } from '../../core/services/auth-prompt.service';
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
import { ConfirmModalComponent } from '../../core/layout/confirm-modal/confirm-modal.component';
import { ToastService } from '../../core/services/toast.service';

const REVIEWS_PAGE_SIZE = 4;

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
    ConfirmModalComponent,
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
  private readonly auth = inject(AuthService);
  private readonly authPrompt = inject(AuthPromptService);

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
  readonly reviewToDelete = signal<Review | null>(null);
  readonly deletingReviewId = signal<number | null>(null);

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
    return page !== null && this.reviews().length < page.totalElements;
  });

  constructor() {
    if (this.auth.isAuthenticated()) {
      this.favorites.load().pipe(takeUntilDestroyed()).subscribe();
    }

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
          this.reviewToDelete.set(null);
          this.deletingReviewId.set(null);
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
        catchError(() => {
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

  onDeleteReviewRequested(review: Review): void {
    if (this.deletingReviewId() !== null) return;
    this.reviewToDelete.set(review);
  }

  dismissDeleteReview(): void {
    if (this.deletingReviewId() !== null) return;
    this.reviewToDelete.set(null);
  }

  confirmDeleteReview(): void {
    const target = this.reviewToDelete();
    const id = this.business()?.id;
    if (!target || id === undefined || this.deletingReviewId() !== null) return;

    this.deletingReviewId.set(target.id);
    this.reviewToDelete.set(null);

    this.reviewApi
      .delete(target.id)
      .pipe(
        switchMap(() =>
          forkJoin({
            summary: this.reviewApi.getSummary(id),
            bookings: this.reviewApi.getUnreviewedBookings(id),
          }),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: ({ summary, bookings }) => {
          if (this.business()?.id !== id) return;
          this.reviews.update((list) => list.filter((r) => r.id !== target.id));
          this.reviewPage.update((page) =>
            page ? { ...page, totalElements: Math.max(0, page.totalElements - 1) } : null,
          );
          this.summary.set(summary);
          this.bookings.set(bookings);
          this.deletingReviewId.set(null);
          this.toast.show('BUSINESS_DETAIL.REVIEW_DELETED');
          if (this.reviews().length === 0 && this.hasMoreReviews()) {
            this.loadMoreReviews();
          }
        },
        error: () => {
          this.deletingReviewId.set(null);
          this.toast.show('BUSINESS_DETAIL.REVIEW_DELETE_ERROR');
        },
      });
  }

  loadMoreReviews(): void {
    const current = this.reviewPage();
    const id = this.business()?.id;
    if (!current || id === undefined || this.loadingMore()) return;

    const loaded = this.reviews().length;
    const basePage = Math.floor(loaded / REVIEWS_PAGE_SIZE);
    const misaligned = loaded % REVIEWS_PAGE_SIZE !== 0;
    const hasFollowingPage = (basePage + 1) * REVIEWS_PAGE_SIZE < current.totalElements;

    const pages$: Observable<ReviewPage[]> =
      misaligned && hasFollowingPage
        ? forkJoin([
            this.withAvatars(this.reviewApi.getReviews(id, basePage, REVIEWS_PAGE_SIZE)),
            this.withAvatars(this.reviewApi.getReviews(id, basePage + 1, REVIEWS_PAGE_SIZE)),
          ])
        : this.withAvatars(this.reviewApi.getReviews(id, basePage, REVIEWS_PAGE_SIZE)).pipe(
            map((page) => [page]),
          );

    this.loadingMore.set(true);
    pages$.pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: (pages) => {
        if (this.business()?.id !== id) return;
        const lastPage = pages[pages.length - 1];
        this.reviewPage.set(lastPage);
        this.reviews.update((list) => {
          const seen = new Set(list.map((r) => r.id));
          const incoming = pages.flatMap((p) => p.content).filter((r) => !seen.has(r.id));
          return [...list, ...incoming];
        });
        this.loadingMore.set(false);
      },
      error: () => this.loadingMore.set(false),
    });
  }

  onChooseService(service: ServiceOffer): void {
    if (!this.authPrompt.require('AUTH_PROMPT.REASON.BOOK')) return;
    this.selectedService.set(service);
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
      reviews: this.withAvatars(this.reviewApi.getReviews(id, 0, REVIEWS_PAGE_SIZE)),
      // vizitatorii nelogați nu au programări de recenzat
      bookings: this.auth.isAuthenticated()
        ? this.reviewApi.getUnreviewedBookings(id)
        : of<ReviewableBooking[]>([]),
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
