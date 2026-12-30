package com.byteforge.setorabackend.translation;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class TranslationConfig {

    @Bean
    public TranslationProvider translationProvider(
            @Value("${setora.translation.provider:none}") String provider,
            @Value("${setora.translation.deepl.auth-key:}") String deeplAuthKey) {
        if ("deepl".equalsIgnoreCase(provider) && !deeplAuthKey.isBlank()) {
            log.info("Translation provider: DeepL");
            return new DeepLTranslationProvider(deeplAuthKey);
        }
        log.info("Translation provider: disabled");
        return new DisabledTranslationProvider();
    }
}
