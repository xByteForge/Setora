package com.byteforge.setorabackend.review;

import com.byteforge.setorabackend.appointment.dtos.AppointmentResponseDto;
import com.byteforge.setorabackend.common.PaginationParams;
import com.byteforge.setorabackend.review.dtos.CreateReviewRequestDto;
import com.byteforge.setorabackend.review.dtos.ReviewResponseDto;
import com.byteforge.setorabackend.review.dtos.ReviewsSummary;
import com.byteforge.setorabackend.review.translation.ReviewTranslationResponseDto;
import com.byteforge.setorabackend.review.translation.ReviewTranslationService;
import com.byteforge.setorabackend.translation.Language;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;
    private final ReviewTranslationService reviewTranslationService;

    // per user
    @GetMapping("/reviews/{businessId}/unreviewed-bookings")
    public ResponseEntity<@NonNull List<AppointmentResponseDto>> getUnreviewedCompletedBookings(
            @AuthenticationPrincipal Jwt jwt, @PathVariable int businessId) {
        return ResponseEntity.ok(reviewService.getUnreviewedCompletedBookings(currentUserId(jwt), businessId));
    }

    @GetMapping("/reviews/{businessId}")
    public ResponseEntity<@NonNull PagedModel<@NonNull ReviewResponseDto>> getReviews(
            @PathVariable int businessId, @Valid @ModelAttribute PaginationParams pageParams) {
        return ResponseEntity.ok(reviewService.getReviews(businessId, pageParams));
    }

    @GetMapping("/reviews/{businessId}/summary")
    public ResponseEntity<@NonNull ReviewsSummary> getReviewSummary(@PathVariable int businessId) {
        return ResponseEntity.ok(reviewService.getReviewsSummary(businessId));
    }

    // lang: "ro" or "en", usually the language the user has selected in the app
    @GetMapping("/reviews/{reviewId}/translation")
    public ResponseEntity<@NonNull ReviewTranslationResponseDto> translateReview(
            @PathVariable int reviewId, @RequestParam String lang) {
        Language target = Language.fromCode(lang)
                .orElseThrow(() -> new IllegalArgumentException("Unsupported language: " + lang));
        return ResponseEntity.ok(reviewTranslationService.translate(reviewId, target));
    }

    @PostMapping("/reviews")
    public ResponseEntity<@NonNull ReviewResponseDto> createReview(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateReviewRequestDto request) {
        ReviewResponseDto created = reviewService.createReview(currentUserId(jwt), request);

        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();

        return ResponseEntity.created(location).body(created);
    }

    @DeleteMapping("/reviews/{reviewId}")
    public ResponseEntity<Void> deleteReview(@AuthenticationPrincipal Jwt jwt, @PathVariable int reviewId) {
        reviewService.deleteReview(currentUserId(jwt), reviewId);
        return ResponseEntity.noContent().build();
    }

    private int currentUserId(Jwt jwt) {
        return Integer.parseInt(Objects.requireNonNull(jwt.getSubject()));
    }
}
