package com.documind.exception;

import com.documind.dto.ApiError;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Turns every exception into an {@link ApiError}. */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Object> handleApiException(ApiException ex) {
        if (ex.getStatus().is5xxServerError()) {
            log.warn("{}: {}", ex.getCode(), ex.getMessage(), ex.getCause());
        }
        return respond(ex.getStatus(), HttpHeaders.EMPTY, ex.getCode(), ex.getMessage(), List.of());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex) {
        List<ApiError.FieldError> errors = ex.getConstraintViolations().stream()
                .map(v -> new ApiError.FieldError(v.getPropertyPath().toString(), v.getMessage()))
                .toList();
        return validationFailed(HttpHeaders.EMPTY, errors);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex) {
        log.error("Unhandled error", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, HttpHeaders.EMPTY, "INTERNAL_ERROR",
                "Something went wrong. Please try again.", List.of());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return validationFailed(headers, toFieldErrors(ex));
    }

    /** Every other exception Spring MVC raises itself, such as 404, 405, 413 and 415. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.valueOf(statusCode.value());
        if (status.is5xxServerError()) {
            log.error("Request failed", ex);
        }
        return respond(status, headers, status.name(), messageFor(status), List.of());
    }

    private static List<ApiError.FieldError> toFieldErrors(BindException ex) {
        return Stream.concat(
                ex.getFieldErrors().stream()
                        .map(e -> new ApiError.FieldError(e.getField(), e.getDefaultMessage())),
                ex.getGlobalErrors().stream()
                        .map(e -> new ApiError.FieldError(e.getObjectName(), e.getDefaultMessage())))
                .toList();
    }

    private static ResponseEntity<Object> validationFailed(HttpHeaders headers, List<ApiError.FieldError> errors) {
        String message = errors.size() == 1 ? errors.get(0).message() : "Please correct the highlighted fields.";
        return respond(HttpStatus.BAD_REQUEST, headers, "VALIDATION_FAILED", message, errors);
    }

    private static String messageFor(HttpStatus status) {
        return switch (status) {
            case BAD_REQUEST -> "The request is not valid.";
            case NOT_FOUND -> "The requested resource was not found.";
            case METHOD_NOT_ALLOWED -> "This method is not supported here.";
            case PAYLOAD_TOO_LARGE -> "The file is too large. The limit is 10 MB.";
            case UNSUPPORTED_MEDIA_TYPE -> "This content type is not supported.";
            default -> status.is5xxServerError()
                    ? "Something went wrong. Please try again."
                    : status.getReasonPhrase();
        };
    }

    private static ResponseEntity<Object> respond(
            HttpStatus status, HttpHeaders headers, String code, String message, List<ApiError.FieldError> errors) {
        return ResponseEntity.status(status)
                .headers(headers)
                .body(new ApiError(Instant.now(), status.value(), code, message, errors));
    }
}
