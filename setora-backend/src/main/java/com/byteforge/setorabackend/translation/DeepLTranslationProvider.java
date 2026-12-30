package com.byteforge.setorabackend.translation;

import com.byteforge.setorabackend.error.exceptions.TranslationUnavailableException;
import com.deepl.api.DeepLClient;
import com.deepl.api.DeepLException;
import com.deepl.api.TextResult;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class DeepLTranslationProvider implements TranslationProvider {

    private final DeepLClient client;

    // free keys (ending in ":fx") are sent to api-free.deepl.com by the client itself
    public DeepLTranslationProvider(String authKey) {
        this.client = new DeepLClient(authKey);
    }

    @Override
    public TranslationResult translate(String text, Language target) {
        try {
            TextResult result = client.translateText(text, null, target.getDeeplTargetCode());
            Language detected =
                    Language.fromCode(result.getDetectedSourceLanguage()).orElse(null);
            return new TranslationResult(result.getText(), detected);
        } catch (DeepLException e) {
            log.warn("DeepL translation failed: {}", e.getMessage());
            throw new TranslationUnavailableException("Translation is not available right now", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TranslationUnavailableException("Translation was interrupted", e);
        }
    }
}
