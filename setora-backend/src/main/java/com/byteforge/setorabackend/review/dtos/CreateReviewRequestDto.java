package com.byteforge.setorabackend.review.dtos;

import com.byteforge.setorabackend.review.Review;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateReviewRequestDto(
        @NotNull Integer businessId,
        @NotNull Integer appointmentId,

        @NotNull @Min(Review.MIN_RATING) @Max(Review.MAX_RATING)
        Integer rating,

        @Size(max = Review.MAX_CONTENT_LENGTH) String content) {}
