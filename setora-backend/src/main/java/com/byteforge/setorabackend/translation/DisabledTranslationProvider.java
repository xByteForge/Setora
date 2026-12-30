package com.byteforge.setorabackend.translation;

import com.byteforge.setorabackend.error.exceptions.TranslationUnavailableException;

// used when no provider is configured, so the app still starts without an API key
public class DisabledTranslationProvider implements TranslationProvider {

    @Override
    public TranslationResult translate(String text, Language target) {
        throw new TranslationUnavailableException("Translation is not configured");
    }
}
