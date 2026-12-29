package com.byteforge.setorabackend.error.exceptions;

public class TranslationUnavailableException extends RuntimeException {
    public TranslationUnavailableException(String message) {
        super(message);
    }

    public TranslationUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
