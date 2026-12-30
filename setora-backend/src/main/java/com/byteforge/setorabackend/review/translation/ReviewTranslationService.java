package com.byteforge.setorabackend.review.translation;

import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.review.Review;
import com.byteforge.setorabackend.review.ReviewRepository;
import com.byteforge.setorabackend.translation.Language;
import com.byteforge.setorabackend.translation.TranslationProvider;
import com.byteforge.setorabackend.translation.TranslationResult;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ReviewTranslationService {

    public static final String CACHE_NAME = "reviewTranslations";

    private final ReviewRepository reviewRepository;
    private final TranslationProvider translationProvider;

    // reviews cannot be edited, so a cached translation never goes stale;
    // no transaction on purpose: the external call should not hold a database connection
    @Cacheable(cacheNames = CACHE_NAME, key = "#reviewId + ':' + #target")
    public ReviewTranslationResponseDto translate(int reviewId, Language target) {
        Review review =
                reviewRepository.findById(reviewId).orElseThrow(() -> new EntityNotFoundException("Review not found"));

        String content = review.getContent();
        if (content == null || content.isBlank()) {
            throw new InvalidInputException("This review has no text to translate");
        }

        TranslationResult result = translationProvider.translate(content, target);
        Language source = result.detectedSource();

        if (source == target) {
            return new ReviewTranslationResponseDto(reviewId, source, target, content, false);
        }
        return new ReviewTranslationResponseDto(reviewId, source, target, result.text(), true);
    }
}
