package com.byteforge.setorabackend.error;

import com.byteforge.setorabackend.error.exceptions.*;
import jakarta.persistence.EntityNotFoundException;
import java.util.stream.Collectors;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Helper method to avoid repeating response construction
    private ResponseEntity<@NonNull ApiErrorResponse> error(
            HttpStatus status, String code, String message, String fieldErrors) {
        return ResponseEntity.status(status).body(new ApiErrorResponse(code, message, fieldErrors));
    }

    // ==========================================
    // CUSTOM BUSINESS EXCEPTIONS
    // ==========================================

    @ExceptionHandler(SlotTakenException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleSlotTaken(SlotTakenException ex) {
        return error(HttpStatus.CONFLICT, "SLOT_TAKEN", ex.getMessage(), "");
    }

    @ExceptionHandler(PriceChangedException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handlePriceChanged(PriceChangedException ex) {
        return error(HttpStatus.CONFLICT, "PRICE_CHANGED", ex.getMessage(), "");
    }

    @ExceptionHandler(InvalidStateException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleInvalidState(InvalidStateException ex) {
        return error(HttpStatus.CONFLICT, "INVALID_STATE", ex.getMessage(), "");
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleIllegalState(IllegalStateException ex) {
        return error(HttpStatus.CONFLICT, "INVALID_STATE", ex.getMessage(), "");
    }

    @ExceptionHandler(InvalidAvatarException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleInvalidAvatarException(InvalidAvatarException ex) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_AVATAR", ex.getMessage(), "");
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleMissingServletRequestPart(
            MissingServletRequestPartException ex) {
        return error(HttpStatus.BAD_REQUEST, "MISSING_PART", ex.getMessage(), "");
    }

    @ExceptionHandler(AvatarStorageException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleAvatarStorage(AvatarStorageException ex) {
        log.error(ex.getMessage(), ex);
        return error(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "AVATAR_STORAGE_PROBLEM",
                "A problem occurred on the server when storing your avatar. ",
                "");
    }

    @ExceptionHandler(InvalidInputException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleInvalidInput(InvalidInputException ex) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_INPUT", ex.getMessage(), "");
    }

    @ExceptionHandler(InvalidPasswordException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleInvalidPassword(InvalidPasswordException ex) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_PASSWORD", ex.getMessage(), "");
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleInvalidCredentials(InvalidCredentialsException ex) {
        return error(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", ex.getMessage(), "");
    }

    @ExceptionHandler(AccountConflictException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleAccountConflict(AccountConflictException ex) {
        return error(HttpStatus.CONFLICT, "ACCOUNT_CONFLICT", ex.getMessage(), "");
    }

    @ExceptionHandler(DataConflictException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleDataConflict(DataConflictException ex) {
        return error(HttpStatus.CONFLICT, "DATA_CONFLICT", ex.getMessage(), "");
    }

    @ExceptionHandler(InvalidFileException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidFile(InvalidFileException ex) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_FILE", ex.getMessage(), "");
    }

    @ExceptionHandler(FileStorageException.class)
    public ResponseEntity<ApiErrorResponse> handleFileStorage(FileStorageException ex) {
        log.error(ex.getMessage(), ex);
        return error(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "FILE_STORAGE_PROBLEM",
                "A problem occurred on the server when storing the file.",
                "");
    }

    @ExceptionHandler(TranslationUnavailableException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleTranslationUnavailable(TranslationUnavailableException ex) {
        return error(HttpStatus.SERVICE_UNAVAILABLE, "TRANSLATION_UNAVAILABLE", ex.getMessage(), "");
    }

    // ==========================================
    // STANDARD EXCEPTIONS
    // ==========================================

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleInvalidArgument(IllegalArgumentException ex) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_INPUT", ex.getMessage(), "");
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleNotFound(EntityNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "NOT_FOUND", ex.getMessage(), "");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> tooLarge(MaxUploadSizeExceededException e) {
        return error(
                HttpStatus.CONTENT_TOO_LARGE,
                "UPLOAD_SIZE_ERROR",
                "Uploaded file or request exceeds the maximum allowed size.",
                "");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleForbidden(AccessDeniedException ex) {
        return error(HttpStatus.FORBIDDEN, "FORBIDDEN", "You are not allowed to perform this action.", "");
    }

    // without this, the Exception fallback below would turn these into 500
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleResponseStatus(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String message = ex.getReason() != null ? ex.getReason() : status.getReasonPhrase();
        return error(status, status.name(), message, "");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return error(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "The request body is missing or malformed.", "");
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleConflict(ConflictException ex) {
        return error(HttpStatus.CONFLICT, "CONFLICT", ex.getMessage(), "");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String message = String.format("Invalid value for parameter '%s'", ex.getName());
        return error(HttpStatus.BAD_REQUEST, "TYPE_MISMATCH", message, "");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleMissingParameter(
            MissingServletRequestParameterException ex) {
        String message = String.format("Missing required parameter '%s'", ex.getParameterName());
        return error(HttpStatus.BAD_REQUEST, "MISSING_PARAMETER", message, "");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleValidationExceptions(MethodArgumentNotValidException ex) {
        String fieldErrors = ex.getAllErrors().stream()
                .map(error -> error instanceof FieldError fieldError
                        ? fieldError.getField() + ": " + fieldError.getDefaultMessage()
                        : error.getDefaultMessage())
                .collect(Collectors.joining("; "));

        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "The request contains invalid fields.", fieldErrors);
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleLockTimeout(PessimisticLockingFailureException ex) {
        return error(HttpStatus.CONFLICT, "RESOURCE_BUSY", "The resource is busy, please try again", "");
    }

    // ==========================================
    // FALLBACK
    // ==========================================

    @ExceptionHandler(Exception.class)
    public ResponseEntity<@NonNull ApiErrorResponse> handleUnexpected(Exception ex) {
        log.error(ex.getMessage(), ex);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "UNKNOWN", "An unexpected error occurred.", "");
    }
}
