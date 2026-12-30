package com.byteforge.setorabackend.translation;

// detectedSource is null when the original text is not in a supported language
public record TranslationResult(String text, Language detectedSource) {}
