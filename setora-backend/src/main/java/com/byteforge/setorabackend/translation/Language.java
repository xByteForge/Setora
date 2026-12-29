package com.byteforge.setorabackend.translation;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;
import java.util.Optional;

public enum Language {
    RO("ro", "ro"),
    EN("en", "en-GB");

    private final String code;
    // DeepL wants a regional variant for English targets
    private final String deeplTargetCode;

    Language(String code, String deeplTargetCode) {
        this.code = code;
        this.deeplTargetCode = deeplTargetCode;
    }

    @JsonValue
    public String getCode() {
        return code;
    }

    public String getDeeplTargetCode() {
        return deeplTargetCode;
    }

    // accepts "ro", "EN", "en-US" etc.; empty when the language is not supported
    public static Optional<Language> fromCode(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        String base = value.trim().toLowerCase(Locale.ROOT).split("[-_]")[0];
        for (Language language : values()) {
            if (language.code.equals(base)) {
                return Optional.of(language);
            }
        }
        return Optional.empty();
    }
}
