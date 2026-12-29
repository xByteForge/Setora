package com.byteforge.setorabackend.unit.review;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.error.exceptions.InvalidInputException;
import com.byteforge.setorabackend.error.exceptions.TranslationUnavailableException;
import com.byteforge.setorabackend.review.Review;
import com.byteforge.setorabackend.review.ReviewRepository;
import com.byteforge.setorabackend.review.translation.ReviewTranslationResponseDto;
import com.byteforge.setorabackend.review.translation.ReviewTranslationService;
import com.byteforge.setorabackend.translation.Language;
import com.byteforge.setorabackend.translation.TranslationProvider;
import com.byteforge.setorabackend.translation.TranslationResult;
import jakarta.persistence.EntityNotFoundException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReviewTranslationServiceTest {

    private static final int REVIEW_ID = 900;
    private static final String ROMANIAN_CONTENT = "Foarte multumit de tuns";
    private static final String ENGLISH_CONTENT = "Very happy with the haircut";

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private TranslationProvider translationProvider;

    @InjectMocks
    private ReviewTranslationService reviewTranslationService;

    private Review reviewWithContent(String content) {
        Review review = new Review();
        review.setId(REVIEW_ID);
        review.setContent(content);
        return review;
    }

    @Test
    void translate_reviewNotFound_throwsEntityNotFoundException() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> reviewTranslationService.translate(REVIEW_ID, Language.EN));
        verifyNoInteractions(translationProvider);
    }

    @Test
    void translate_emptyContent_throwsInvalidInputException() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(reviewWithContent(null)));

        assertThrows(InvalidInputException.class, () -> reviewTranslationService.translate(REVIEW_ID, Language.EN));
        verifyNoInteractions(translationProvider);
    }

    @Test
    void translate_differentLanguage_returnsTranslatedText() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(reviewWithContent(ROMANIAN_CONTENT)));
        when(translationProvider.translate(ROMANIAN_CONTENT, Language.EN))
                .thenReturn(new TranslationResult(ENGLISH_CONTENT, Language.RO));

        ReviewTranslationResponseDto result = reviewTranslationService.translate(REVIEW_ID, Language.EN);

        assertEquals(
                new ReviewTranslationResponseDto(REVIEW_ID, Language.RO, Language.EN, ENGLISH_CONTENT, true), result);
    }

    @Test
    void translate_sameLanguage_returnsOriginalNotTranslated() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(reviewWithContent(ROMANIAN_CONTENT)));
        when(translationProvider.translate(ROMANIAN_CONTENT, Language.RO))
                .thenReturn(new TranslationResult(ROMANIAN_CONTENT + " (changed)", Language.RO));

        ReviewTranslationResponseDto result = reviewTranslationService.translate(REVIEW_ID, Language.RO);

        assertEquals(
                new ReviewTranslationResponseDto(REVIEW_ID, Language.RO, Language.RO, ROMANIAN_CONTENT, false), result);
    }

    @Test
    void translate_providerUnavailable_throwsTranslationUnavailableException() {
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(reviewWithContent(ROMANIAN_CONTENT)));
        when(translationProvider.translate(any(), any()))
                .thenThrow(new TranslationUnavailableException("Translation is not configured"));

        assertThrows(
                TranslationUnavailableException.class,
                () -> reviewTranslationService.translate(REVIEW_ID, Language.EN));
    }
}
