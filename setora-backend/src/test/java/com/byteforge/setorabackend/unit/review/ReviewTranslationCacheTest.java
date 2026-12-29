package com.byteforge.setorabackend.unit.review;

import static org.mockito.Mockito.*;

import com.byteforge.setorabackend.review.Review;
import com.byteforge.setorabackend.review.ReviewRepository;
import com.byteforge.setorabackend.review.translation.ReviewTranslationService;
import com.byteforge.setorabackend.translation.Language;
import com.byteforge.setorabackend.translation.TranslationProvider;
import com.byteforge.setorabackend.translation.TranslationResult;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

@SpringJUnitConfig(ReviewTranslationCacheTest.CacheTestConfig.class)
class ReviewTranslationCacheTest {

    private static final int REVIEW_ID = 900;
    private static final String ROMANIAN_CONTENT = "Foarte multumit de tuns";

    @Configuration
    @EnableCaching
    @Import(ReviewTranslationService.class)
    static class CacheTestConfig {
        @Bean
        CacheManager cacheManager() {
            return new ConcurrentMapCacheManager(ReviewTranslationService.CACHE_NAME);
        }
    }

    @MockitoBean
    private ReviewRepository reviewRepository;

    @MockitoBean
    private TranslationProvider translationProvider;

    @Autowired
    private ReviewTranslationService reviewTranslationService;

    @Test
    void translate_calledTwice_callsProviderOnce() {
        Review review = new Review();
        review.setId(REVIEW_ID);
        review.setContent(ROMANIAN_CONTENT);
        when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));
        when(translationProvider.translate(ROMANIAN_CONTENT, Language.EN))
                .thenReturn(new TranslationResult("Very happy with the haircut", Language.RO));

        reviewTranslationService.translate(REVIEW_ID, Language.EN);
        reviewTranslationService.translate(REVIEW_ID, Language.EN);

        verify(translationProvider, times(1)).translate(ROMANIAN_CONTENT, Language.EN);
    }
}
