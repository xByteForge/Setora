package com.byteforge.setorabackend.review;

import com.byteforge.setorabackend.appointment.Appointment;
import com.byteforge.setorabackend.appointment.AppointmentStatus;
import com.byteforge.setorabackend.appointment.dtos.AppointmentMapper;
import com.byteforge.setorabackend.appointment.dtos.AppointmentResponseDto;
import com.byteforge.setorabackend.business.service.BusinessService;
import com.byteforge.setorabackend.common.BusinessConsistency;
import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.common.event.ActionType;
import com.byteforge.setorabackend.common.event.DomainEvent;
import com.byteforge.setorabackend.error.exceptions.DataConflictException;
import com.byteforge.setorabackend.error.exceptions.InvalidStateException;
import com.byteforge.setorabackend.review.dtos.CreateReviewRequestDto;
import com.byteforge.setorabackend.review.dtos.ReviewMapper;
import com.byteforge.setorabackend.review.dtos.ReviewResponseDto;
import com.byteforge.setorabackend.review.dtos.ReviewsSummary;
import com.byteforge.setorabackend.review.events.ReviewSnapshot;
import com.byteforge.setorabackend.user.User;
import com.byteforge.setorabackend.user.UserService;
import jakarta.persistence.EntityNotFoundException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final BusinessService businessService;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;

    // attended appointments of the client at this business that have no review yet
    @Transactional(readOnly = true)
    public List<AppointmentResponseDto> getUnreviewedCompletedBookings(int clientId, int businessId) {
        businessService.findById(businessId);

        return reviewRepository
                .findAppointmentsWithoutReview(clientId, businessId, AppointmentStatus.CONFIRMED, Instant.now())
                .stream()
                .map(AppointmentMapper::toResponseDto)
                .toList();
    }

    @Transactional
    public ReviewResponseDto createReview(int userId, CreateReviewRequestDto request) {
        User user = userService.findActiveUserById(userId);

        // locks the appointment row, so two reviews for it cannot be created at the same time
        Appointment appointment = reviewRepository
                .findAppointmentByIdForUpdate(request.appointmentId())
                .orElseThrow(() -> new EntityNotFoundException("Appointment not found"));

        if (!isClientOf(appointment, userId)) {
            throw new AccessDeniedException("You can only review your own appointments");
        }

        if (appointment.getStatus() != AppointmentStatus.CONFIRMED) {
            throw new InvalidStateException("Only confirmed appointments can be reviewed");
        }

        Instant now = Instant.now();
        if (!hasAppointmentTakenPlace(appointment, now)) {
            throw new InvalidStateException("You can review an appointment only after it took place");
        }

        BusinessConsistency.requireServiceInBusiness(appointment.getServiceItem(), request.businessId());
        BusinessConsistency.requireEmployeeInBusiness(appointment.getEmployee(), request.businessId());

        if (reviewRepository.existsByAppointment_Id(appointment.getId())) {
            throw new InvalidStateException("This appointment already has a review");
        }

        Review review = new Review();
        review.setRating(request.rating().shortValue());
        review.setContent(normalizeContent(request.content()));
        review.setPublishedAt(now);
        review.setUser(user);
        review.setAppointment(appointment);

        try {
            Review saved = reviewRepository.saveAndFlush(review);
            eventPublisher.publishEvent(DomainEvent.of(ActionType.REVIEW_CREATED, userId, ReviewSnapshot.from(saved)));
            return ReviewMapper.toResponseDto(saved);
        } catch (DataIntegrityViolationException e) {
            throw new DataConflictException("This appointment already has a review", e);
        }
    }

    @Transactional
    public void deleteReview(int userId, int reviewId) {
        Review review =
                reviewRepository.findById(reviewId).orElseThrow(() -> new EntityNotFoundException("Review not found"));

        if (review.getUser().getId() != userId) {
            throw new AccessDeniedException("You can only delete your own reviews");
        }

        // snapshot taken before the delete, while the review and its relations are still loaded
        ReviewSnapshot snapshot = ReviewSnapshot.from(review);
        reviewRepository.delete(review);
        eventPublisher.publishEvent(DomainEvent.of(ActionType.REVIEW_DELETED, userId, snapshot));
    }

    @Transactional(readOnly = true)
    public PagedModel<ReviewResponseDto> getReviews(int businessId, PaginationParams pageParams) {
        businessService.findById(businessId);

        Pageable pageable =
                PageRequest.of(pageParams.page(), pageParams.size(), Sort.by(Sort.Direction.DESC, "publishedAt"));

        return new PagedModel<>(reviewRepository
                .findByAppointment_ServiceItem_Business_Id(businessId, pageable)
                .map(ReviewMapper::toResponseDto));
    }

    // when an appointment counts as attended; kept separate because the rule may change
    private boolean hasAppointmentTakenPlace(Appointment appointment, Instant reviewDate) {
        return appointment.getInterval().getEnd().isBefore(reviewDate);
    }

    private boolean isClientOf(Appointment appointment, int userId) {
        return appointment.getClient() != null && appointment.getClient().getId() == userId;
    }

    private String normalizeContent(String content) {
        if (content == null || content.isBlank()) {
            return null;
        }
        return content.trim();
    }

    public ReviewsSummary getReviewsSummary(int businessId) {
        businessService.findById(businessId); // throws if business does not exist

        List<Object[]> results = reviewRepository.getReviewSummary(businessId);

        int total = 0;
        int weightedSum = 0;
        Map<Integer, Integer> nrRatingsPerStar = new HashMap<>();

        for (int rating = 1; rating <= 5; rating++) {
            nrRatingsPerStar.put(rating, 0);
        }
        for (Object[] row : results) {
            int rating = ((Number) row[0]).intValue();
            int count = ((Number) row[1]).intValue();

            total += count;
            weightedSum += rating * count;

            nrRatingsPerStar.put(rating, count);
        }

        float average = total == 0 ? 0 : ((float) weightedSum / total);

        return new ReviewsSummary(total, average, nrRatingsPerStar);
    }
}
