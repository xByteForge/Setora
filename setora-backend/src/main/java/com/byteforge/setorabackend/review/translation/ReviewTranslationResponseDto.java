package com.byteforge.setorabackend.review.translation;

import com.byteforge.setorabackend.translation.Language;

// translated is false when the review is already in the target language (content is then the original)
public record ReviewTranslationResponseDto(
        int reviewId, Language sourceLanguage, Language targetLanguage, String content, boolean translated) {}
