package com.byteforge.setorabackend.translation;

public interface TranslationProvider {

    TranslationResult translate(String text, Language target);
}
