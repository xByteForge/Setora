package com.byteforge.setorabackend.review;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.dtos.AppointmentResponseDto;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.service.BusinessService;
import com.byteforge.setorabackend.common.DateTimeInterval;
import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.employees.model.Employee;
import com.byteforge.setorabackend.error.exceptions.DataConflictException;
import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.error.exceptions.InvalidStateException;
import com.byteforge.setorabackend.review.dtos.CreateReviewRequestDto;
import com.byteforge.setorabackend.review.dtos.ReviewResponseDto;
import com.byteforge.setorabackend.review.dtos.ReviewsSummary;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.security.access.AccessDeniedException;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    private static final int BUSINESS_ID = 1;
    private static final int OTHER_BUSINESS_ID = 2;
    private static final int CLIENT_ID = 100;
    private static final int OTHER_CLIENT_ID = 101;
    private static final int APPOINTMENT_ID = 500;
    private static final int REVIEW_ID = 900;
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Europe/Bucharest");

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private BusinessService businessService;

    @Mock
    private UserService userService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private ReviewService reviewService;

    private Business business;
    private Business otherBusiness;
    private ServiceItem service;
    private Employee employee;
    private User client;
    private User otherClient;
    private Appointment pastAppointment;

    @BeforeEach
    void setUp() {
        business = createBusiness(BUSINESS_ID);
        otherBusiness = createBusiness(OTHER_BUSINESS_ID);
        service = createService(10, business);
        employee = createEmployee(20, business, createUser(50, "George", "Ionescu"));
        employee.getServiceItems().add(service);
        client = createUser(CLIENT_ID, "Maria", "Popescu");
        otherClient = createUser(OTHER_CLIENT_ID, "Ana", "Pop");

        Instant start = Instant.now().minus(Duration.ofDays(2));
        pastAppointment = createAppointment(APPOINTMENT_ID, client, start, start.plus(Duration.ofMinutes(45)));
    }

    // region createReview

    @Test
    void createReview_validRequest_savesReviewWithUserAppointmentAndPublishDate() {
        stubUserAndLockedAppointment(pastAppointment);
        when(reviewRepository.existsByAppointment_Id(APPOINTMENT_ID)).thenReturn(false);
        stubSaveAndFlush();

        Instant before = Instant.now();
        ReviewResponseDto response = reviewService.createReview(CLIENT_ID, request(5, "  Great haircut!  "));
        Instant after = Instant.now();

        ArgumentCaptor<Review> captor = ArgumentCaptor.forClass(Review.class);
        verify(reviewRepository).saveAndFlush(captor.capture());
        Review saved = captor.getValue();

        assertEquals(5, saved.getRating());
        assertEquals("Great haircut!", saved.getContent());
        assertSame(client, saved.getUser());
        assertSame(pastAppointment, saved.getAppointment());
        assertFalse(saved.getPublishedAt().isBefore(before));
        assertFalse(saved.getPublishedAt().isAfter(after));

        assertEquals(REVIEW_ID, response.id());
        assertEquals(APPOINTMENT_ID, response.appointmentId());
        assertEquals(
                LocalDate.ofInstant(pastAppointment.getInterval().getStart(), BUSINESS_ZONE),
                response.appointmentDate());
        assertEquals(CLIENT_ID, response.userId());
        assertEquals("Maria Popescu", response.userName());
        assertEquals("Haircut", response.serviceName());
        assertEquals("George Ionescu", response.employeeName());
    }

    @Test
    void createReview_validRequest_publishesReviewCreatedEvent() {
        stubUserAndLockedAppointment(pastAppointment);
        when(reviewRepository.existsByAppointment_Id(APPOINTMENT_ID)).thenReturn(false);
        stubSaveAndFlush();

        reviewService.createReview(CLIENT_ID, request(5, "Great haircut!"));

        verify(eventPublisher)
                .publishEvent(
                        argThat((DomainEvent e) -> e.type() == ActionType.REVIEW_CREATED && e.actorId() == CLIENT_ID));
    }

    @Test
    void createReview_nullContent_savesRatingOnlyReview() {
        stubUserAndLockedAppointment(pastAppointment);
        when(reviewRepository.existsByAppointment_Id(APPOINTMENT_ID)).thenReturn(false);
        stubSaveAndFlush();

        ReviewResponseDto response = reviewService.createReview(CLIENT_ID, request(3, null));

        assertNull(response.content());
        assertEquals(3, response.rating());
    }

    @Test
    void createReview_blankContent_storesNullContent() {
        stubUserAndLockedAppointment(pastAppointment);
        when(reviewRepository.existsByAppointment_Id(APPOINTMENT_ID)).thenReturn(false);
        stubSaveAndFlush();

        ReviewResponseDto response = reviewService.createReview(CLIENT_ID, request(4, "   "));

        assertNull(response.content());
    }

    @Test
    void createReview_appointmentLookup_usesRowLock() {
        stubUserAndLockedAppointment(pastAppointment);
        when(reviewRepository.existsByAppointment_Id(APPOINTMENT_ID)).thenReturn(false);
        stubSaveAndFlush();

        reviewService.createReview(CLIENT_ID, request(5, "ok"));

        verify(reviewRepository).findAppointmentByIdForUpdate(APPOINTMENT_ID);
    }

    @Test
    void createReview_employeeNoLongerPerformsService_stillCreatesReview() {
        employee.getServiceItems().clear();
        employee.setActive(false);
        stubUserAndLockedAppointment(pastAppointment);
        when(reviewRepository.existsByAppointment_Id(APPOINTMENT_ID)).thenReturn(false);
        stubSaveAndFlush();

        ReviewResponseDto response = reviewService.createReview(CLIENT_ID, request(4, "Still good"));

        assertEquals(REVIEW_ID, response.id());
    }

    @Test
    void createReview_userNotFound_throwsEntityNotFoundException() {
        when(userService.findActiveUserById(CLIENT_ID)).thenThrow(new EntityNotFoundException("User not found"));

        assertThrows(EntityNotFoundException.class, () -> reviewService.createReview(CLIENT_ID, request(5, "x")));
        verifyNoInteractions(reviewRepository);
    }

    @Test
    void createReview_appointmentNotFound_throwsEntityNotFoundException() {
        when(userService.findActiveUserById(CLIENT_ID)).thenReturn(client);
        when(reviewRepository.findAppointmentByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.empty());

        EntityNotFoundException ex = assertThrows(
                EntityNotFoundException.class, () -> reviewService.createReview(CLIENT_ID, request(5, "x")));
        assertEquals("Appointment not found", ex.getMessage());
        assertNothingSaved();
    }

    @Test
    void createReview_appointmentOfAnotherClient_throwsAccessDeniedException() {
        pastAppointment.setClient(otherClient);
        stubUserAndLockedAppointment(pastAppointment);

        assertThrows(AccessDeniedException.class, () -> reviewService.createReview(CLIENT_ID, request(5, "x")));
        assertNothingSaved();
    }

    @Test
    void createReview_guestAppointment_throwsAccessDeniedException() {
        pastAppointment.setClient(null);
        pastAppointment.setClientName("Guest");
        stubUserAndLockedAppointment(pastAppointment);

        assertThrows(AccessDeniedException.class, () -> reviewService.createReview(CLIENT_ID, request(5, "x")));
        assertNothingSaved();
    }

    @Test
    void createReview_cancelledAppointment_throwsInvalidStateException() {
        pastAppointment.setStatus(AppointmentStatus.CANCELLED);
        stubUserAndLockedAppointment(pastAppointment);

        InvalidStateException ex =
                assertThrows(InvalidStateException.class, () -> reviewService.createReview(CLIENT_ID, request(5, "x")));
        assertEquals("Only confirmed appointments can be reviewed", ex.getMessage());
        assertNothingSaved();
    }

    @Test
    void createReview_unavailableAppointment_throwsInvalidStateException() {
        pastAppointment.setStatus(AppointmentStatus.UNAVAILABLE);
        stubUserAndLockedAppointment(pastAppointment);

        assertThrows(InvalidStateException.class, () -> reviewService.createReview(CLIENT_ID, request(5, "x")));
        assertNothingSaved();
    }

    @Test
    void createReview_appointmentInTheFuture_throwsInvalidStateException() {
        Instant start = Instant.now().plus(Duration.ofDays(1));
        Appointment future = createAppointment(APPOINTMENT_ID, client, start, start.plus(Duration.ofMinutes(45)));
        stubUserAndLockedAppointment(future);

        InvalidStateException ex =
                assertThrows(InvalidStateException.class, () -> reviewService.createReview(CLIENT_ID, request(5, "x")));
        assertEquals("You can review an appointment only after it took place", ex.getMessage());
        assertNothingSaved();
    }

    @Test
    void createReview_appointmentInProgress_throwsInvalidStateException() {
        Instant start = Instant.now().minus(Duration.ofMinutes(10));
        Appointment ongoing = createAppointment(APPOINTMENT_ID, client, start, start.plus(Duration.ofMinutes(45)));
        stubUserAndLockedAppointment(ongoing);

        assertThrows(InvalidStateException.class, () -> reviewService.createReview(CLIENT_ID, request(5, "x")));
        assertNothingSaved();
    }

    @Test
    void createReview_appointmentEndedOneSecondAgo_createsReview() {
        Instant end = Instant.now().minusSeconds(1);
        Appointment justEnded = createAppointment(APPOINTMENT_ID, client, end.minus(Duration.ofMinutes(45)), end);
        stubUserAndLockedAppointment(justEnded);
        when(reviewRepository.existsByAppointment_Id(APPOINTMENT_ID)).thenReturn(false);
        stubSaveAndFlush();

        ReviewResponseDto response = reviewService.createReview(CLIENT_ID, request(5, "Just finished"));

        assertEquals(REVIEW_ID, response.id());
    }

    @Test
    void createReview_appointmentEndsInOneMinute_throwsInvalidStateException() {
        Instant end = Instant.now().plus(Duration.ofMinutes(1));
        Appointment almostOver = createAppointment(APPOINTMENT_ID, client, end.minus(Duration.ofMinutes(45)), end);
        stubUserAndLockedAppointment(almostOver);

        assertThrows(InvalidStateException.class, () -> reviewService.createReview(CLIENT_ID, request(5, "x")));
        assertNothingSaved();
    }

    @Test
    void createReview_businessIdOfAnotherBusiness_throwsInvalidInputException() {
        stubUserAndLockedAppointment(pastAppointment);

        CreateReviewRequestDto request = new CreateReviewRequestDto(OTHER_BUSINESS_ID, APPOINTMENT_ID, 5, "x");

        InvalidInputException ex =
                assertThrows(InvalidInputException.class, () -> reviewService.createReview(CLIENT_ID, request));
        assertEquals("Service does not belong to the specified business", ex.getMessage());
        assertNothingSaved();
    }

    @Test
    void createReview_employeeOfAnotherBusiness_throwsInvalidInputException() {
        employee.setBusiness(otherBusiness);
        stubUserAndLockedAppointment(pastAppointment);

        InvalidInputException ex =
                assertThrows(InvalidInputException.class, () -> reviewService.createReview(CLIENT_ID, request(5, "x")));
        assertEquals("Employee does not belong to the specified business", ex.getMessage());
        assertNothingSaved();
    }

    @Test
    void createReview_appointmentAlreadyReviewed_throwsInvalidStateException() {
        stubUserAndLockedAppointment(pastAppointment);
        when(reviewRepository.existsByAppointment_Id(APPOINTMENT_ID)).thenReturn(true);

        InvalidStateException ex =
                assertThrows(InvalidStateException.class, () -> reviewService.createReview(CLIENT_ID, request(5, "x")));
        assertEquals("This appointment already has a review", ex.getMessage());
        assertNothingSaved();
    }

    @Test
    void createReview_uniqueConstraintViolatedOnInsert_throwsDataConflictException() {
        stubUserAndLockedAppointment(pastAppointment);
        when(reviewRepository.existsByAppointment_Id(APPOINTMENT_ID)).thenReturn(false);
        when(reviewRepository.saveAndFlush(any(Review.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key appointment_id"));

        DataConflictException ex =
                assertThrows(DataConflictException.class, () -> reviewService.createReview(CLIENT_ID, request(5, "x")));
        assertEquals("This appointment already has a review", ex.getMessage());
    }

    // endregion

    // region deleteReview

    @Test
    void deleteReview_ownReview_deletesIt() {
        Review review = createReview(REVIEW_ID, client, pastAppointment);
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));

        reviewService.deleteReview(CLIENT_ID, REVIEW_ID);

        verify(reviewRepository).delete(review);
    }

    @Test
    void deleteReview_ownReview_publishesReviewDeletedEvent() {
        Review review = createReview(REVIEW_ID, client, pastAppointment);
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));

        reviewService.deleteReview(CLIENT_ID, REVIEW_ID);

        verify(eventPublisher)
                .publishEvent(
                        argThat((DomainEvent e) -> e.type() == ActionType.REVIEW_DELETED && e.actorId() == CLIENT_ID));
    }

    @Test
    void deleteReview_reviewOfAnotherUser_doesNotPublishEvent() {
        Review review = createReview(REVIEW_ID, otherClient, pastAppointment);
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));

        assertThrows(AccessDeniedException.class, () -> reviewService.deleteReview(CLIENT_ID, REVIEW_ID));
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void deleteReview_reviewOfAnotherUser_throwsAccessDeniedExceptionAndDoesNotDelete() {
        Review review = createReview(REVIEW_ID, otherClient, pastAppointment);
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));

        assertThrows(AccessDeniedException.class, () -> reviewService.deleteReview(CLIENT_ID, REVIEW_ID));
        verify(reviewRepository, never()).delete(any());
        verify(reviewRepository, never()).deleteById(anyInt());
    }

    @Test
    void deleteReview_reviewNotFound_throwsEntityNotFoundException() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.empty());

        EntityNotFoundException ex =
                assertThrows(EntityNotFoundException.class, () -> reviewService.deleteReview(CLIENT_ID, REVIEW_ID));
        assertEquals("Review not found", ex.getMessage());
        verify(reviewRepository, never()).delete(any());
    }

    // endregion

    // region getReviews

    @Test
    void getReviews_existingBusiness_returnsRequestedPageNewestFirst() {
        Review review = createReview(REVIEW_ID, client, pastAppointment);
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(reviewRepository.findByAppointment_ServiceItem_Business_Id(eq(BUSINESS_ID), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(review), inv.getArgument(1), 6));

        PagedModel<ReviewResponseDto> result = reviewService.getReviews(BUSINESS_ID, new PaginationParams(1, 5));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(reviewRepository).findByAppointment_ServiceItem_Business_Id(eq(BUSINESS_ID), captor.capture());
        Pageable pageable = captor.getValue();
        assertEquals(1, pageable.getPageNumber());
        assertEquals(5, pageable.getPageSize());
        assertEquals(
                Sort.Direction.DESC,
                pageable.getSort().getOrderFor("publishedAt").getDirection());

        assertEquals(1, result.getContent().size());
        assertEquals(REVIEW_ID, result.getContent().getFirst().id());
        assertEquals(6, result.getMetadata().totalElements());
        assertEquals(2, result.getMetadata().totalPages());
    }

    @Test
    void getReviews_defaultPagination_usesFirstPageOfTwenty() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(reviewRepository.findByAppointment_ServiceItem_Business_Id(eq(BUSINESS_ID), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<Review>(List.of(), inv.getArgument(1), 0));

        PagedModel<ReviewResponseDto> result = reviewService.getReviews(BUSINESS_ID, new PaginationParams(null, null));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(reviewRepository).findByAppointment_ServiceItem_Business_Id(eq(BUSINESS_ID), captor.capture());
        assertEquals(0, captor.getValue().getPageNumber());
        assertEquals(20, captor.getValue().getPageSize());
        assertTrue(result.getContent().isEmpty());
    }

    @Test
    void getReviews_appointmentLateInTheEveningUtc_returnsAppointmentDateInBusinessTimezone() {
        // 23:30 UTC on 2026-11-27 is 01:30 on 2026-11-28 in Bucharest
        Instant start = Instant.parse("2026-11-27T23:30:00Z");
        Appointment lateAppointment =
                createAppointment(APPOINTMENT_ID, client, start, start.plus(Duration.ofMinutes(45)));
        Review review = createReview(REVIEW_ID, client, lateAppointment);
        review.setContent(null);
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(reviewRepository.findByAppointment_ServiceItem_Business_Id(eq(BUSINESS_ID), any(Pageable.class)))
                .thenAnswer(inv -> new PageImpl<>(List.of(review), inv.getArgument(1), 1));

        ReviewResponseDto dto = reviewService
                .getReviews(BUSINESS_ID, new PaginationParams(0, 10))
                .getContent()
                .getFirst();

        assertEquals(LocalDate.of(2026, 11, 28), dto.appointmentDate());
        assertNull(dto.content());
        assertEquals(5, dto.rating());
        assertEquals(CLIENT_ID, dto.userId());
        assertEquals("Maria Popescu", dto.userName());
        assertEquals("George Ionescu", dto.employeeName());
    }

    @Test
    void getReviews_businessNotFound_throwsEntityNotFoundException() {
        when(businessService.findById(BUSINESS_ID)).thenThrow(new EntityNotFoundException("Business not found"));

        assertThrows(
                EntityNotFoundException.class,
                () -> reviewService.getReviews(BUSINESS_ID, new PaginationParams(0, 10)));
        verifyNoInteractions(reviewRepository);
    }

    // endregion

    // region getUnreviewedCompletedBookings

    @Test
    void getUnreviewedCompletedBookings_existingBusiness_returnsConfirmedPastAppointmentsOfClient() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(reviewRepository.findAppointmentsWithoutReview(
                        eq(CLIENT_ID), eq(BUSINESS_ID), eq(AppointmentStatus.CONFIRMED), any(Instant.class)))
                .thenReturn(List.of(pastAppointment));

        Instant before = Instant.now();
        List<AppointmentResponseDto> result = reviewService.getUnreviewedCompletedBookings(CLIENT_ID, BUSINESS_ID);
        Instant after = Instant.now();

        ArgumentCaptor<Instant> captor = ArgumentCaptor.forClass(Instant.class);
        verify(reviewRepository)
                .findAppointmentsWithoutReview(
                        eq(CLIENT_ID), eq(BUSINESS_ID), eq(AppointmentStatus.CONFIRMED), captor.capture());
        assertFalse(captor.getValue().isBefore(before));
        assertFalse(captor.getValue().isAfter(after));

        assertEquals(1, result.size());
        assertEquals(APPOINTMENT_ID, result.getFirst().id());
        assertEquals(CLIENT_ID, result.getFirst().clientId());
    }

    @Test
    void getUnreviewedCompletedBookings_nothingToReview_returnsEmptyList() {
        when(businessService.findById(BUSINESS_ID)).thenReturn(business);
        when(reviewRepository.findAppointmentsWithoutReview(
                        eq(CLIENT_ID), eq(BUSINESS_ID), eq(AppointmentStatus.CONFIRMED), any(Instant.class)))
                .thenReturn(List.of());

        assertTrue(reviewService
                .getUnreviewedCompletedBookings(CLIENT_ID, BUSINESS_ID)
                .isEmpty());
    }

    @Test
    void getUnreviewedCompletedBookings_businessNotFound_throwsEntityNotFoundException() {
        when(businessService.findById(BUSINESS_ID)).thenThrow(new EntityNotFoundException("Business not found"));

        assertThrows(
                EntityNotFoundException.class,
                () -> reviewService.getUnreviewedCompletedBookings(CLIENT_ID, BUSINESS_ID));
        verify(reviewRepository, never()).findAppointmentsWithoutReview(anyInt(), anyInt(), any(), any());
    }

    // endregion

    // region getReviewsSummary
    @Test
    void getReviewSummary_businessDoesNotExist_throwsEntityNotFoundException() {
        int businessId = 1;

        when(businessService.findById(businessId)).thenThrow(EntityNotFoundException.class);

        assertThrows(EntityNotFoundException.class, () -> reviewService.getReviewsSummary(businessId));

        verify(reviewRepository, never()).getReviewSummary(anyInt());
    }

    @Test
    void getReviewSummary_businessHasNoReviews_returnsZerosEverywhereSummary() {
        int businessId = 1;

        when(businessService.findById(businessId)).thenReturn(any());
        when(reviewRepository.getReviewSummary(businessId)).thenReturn(List.of());

        ReviewsSummary summary = reviewService.getReviewsSummary(businessId);

        assertEquals(0, summary.total());
        assertEquals(0.0, summary.average());
        assertEquals(
                Map.of(
                        1, 0,
                        2, 0,
                        3, 0,
                        4, 0,
                        5, 0),
                summary.nrRatingsPerStar());
    }

    @Test
    void getReviewSummary_singleRatingCategory_returnsCorrectSummary() {
        int businessId = 1;

        when(businessService.findById(businessId)).thenReturn(any());
        when(reviewRepository.getReviewSummary(businessId))
                .thenReturn(List.<Object[]>of(new Object[] {(short) 5, 10L}));

        ReviewsSummary summary = reviewService.getReviewsSummary(businessId);

        assertEquals(10, summary.total());
        assertEquals(5.0, summary.average());
        assertEquals(
                Map.of(
                        1, 0,
                        2, 0,
                        3, 0,
                        4, 0,
                        5, 10),
                summary.nrRatingsPerStar());
    }

    @Test
    void getReviewSummary_multipleRatingCategories_returnsCorrectSummary() {
        int businessId = 1;

        when(businessService.findById(businessId)).thenReturn(any());
        when(reviewRepository.getReviewSummary(businessId))
                .thenReturn(List.of(
                        new Object[] {(short) 3, 1L}, new Object[] {(short) 4, 2L}, new Object[] {(short) 5, 2L}));

        ReviewsSummary summary = reviewService.getReviewsSummary(businessId);

        assertEquals(5, summary.total());
        assertEquals(4.2, summary.average(), 0.001);
        assertEquals(
                Map.of(
                        1, 0,
                        2, 0,
                        3, 1,
                        4, 2,
                        5, 2),
                summary.nrRatingsPerStar());
    }
    // endregion

    // region helpers

    private void stubUserAndLockedAppointment(Appointment appointment) {
        when(userService.findActiveUserById(CLIENT_ID)).thenReturn(client);
        when(reviewRepository.findAppointmentByIdForUpdate(APPOINTMENT_ID)).thenReturn(Optional.of(appointment));
    }

    private void stubSaveAndFlush() {
        when(reviewRepository.saveAndFlush(any(Review.class))).thenAnswer(inv -> {
            Review review = inv.getArgument(0);
            review.setId(REVIEW_ID);
            return review;
        });
    }

    private void assertNothingSaved() {
        verify(reviewRepository, never()).saveAndFlush(any());
        verify(reviewRepository, never()).save(any());
    }

    private CreateReviewRequestDto request(int rating, String content) {
        return new CreateReviewRequestDto(BUSINESS_ID, APPOINTMENT_ID, rating, content);
    }

    private Business createBusiness(int id) {
        Business b = new Business();
        b.setId(id);
        b.setName("Studio " + id);
        b.setTimezone(BUSINESS_ZONE);
        return b;
    }

    private ServiceItem createService(int id, Business b) {
        ServiceItem s = new ServiceItem();
        s.setId(id);
        s.setBusiness(b);
        s.setName("Haircut");
        s.setDurationMinutes(45);
        s.setPrice(BigDecimal.valueOf(60));
        return s;
    }

    private Employee createEmployee(int id, Business b, User u) {
        Employee e = new Employee();
        e.setId(id);
        e.setBusiness(b);
        e.setUser(u);
        return e;
    }

    private User createUser(int id, String firstName, String lastName) {
        User u = new User();
        u.setId(id);
        u.setFirstName(firstName);
        u.setLastName(lastName);
        u.setEmail(firstName.toLowerCase() + "@example.com");
        return u;
    }

    private Appointment createAppointment(int id, User c, Instant start, Instant end) {
        Appointment a = new Appointment();
        a.setId(id);
        a.setClient(c);
        a.setEmployee(employee);
        a.setServiceItem(service);
        a.setInterval(new DateTimeInterval(start, end));
        a.setStatus(AppointmentStatus.CONFIRMED);
        a.setPriceAtAppointment(service.getPrice());
        return a;
    }

    private Review createReview(int id, User author, Appointment appointment) {
        Review r = new Review();
        r.setId(id);
        r.setRating((short) 5);
        r.setContent("Nice");
        r.setPublishedAt(Instant.now());
        r.setUser(author);
        r.setAppointment(appointment);
        return r;
    }

    // endregion
}
