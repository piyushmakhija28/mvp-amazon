package com.amazon.mvp.exception;

import com.amazon.mvp.dto.ApiResponseDto;
import jakarta.validation.ConstraintViolationException;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Global exception handler translating domain, validation, and security exceptions into unified ApiResponseDto envelopes.
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * Handles all ApplicationException subclasses using their embedded HTTP status code.
     *
     * @param ex application exception instance
     * @return unified error response
     */
    @ExceptionHandler(ApplicationException.class)
    public ResponseEntity<ApiResponseDto<Void>> handleApplicationException(ApplicationException ex) {
        return buildError(ex.getMessage(), HttpStatus.valueOf(ex.getHttpStatus()));
    }

    /**
     * Handles authentication failure exceptions with HTTP 401.
     *
     * @param ex exception instance
     * @return unified error response
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponseDto<Void>> handleUnauthorized(AuthenticationException ex) {
        return buildError(ex.getMessage(), HttpStatus.UNAUTHORIZED);
    }

    /**
     * Handles authorization failure exceptions with HTTP 403.
     *
     * @param ex exception instance
     * @return unified error response
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponseDto<Void>> handleForbidden(AccessDeniedException ex) {
        return buildError(ex.getMessage(), HttpStatus.FORBIDDEN);
    }

    /**
     * Handles Bean Validation failures on Form request bodies with HTTP 400.
     *
     * @param ex validation exception
     * @return unified error response containing field validation messages
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponseDto<Void>> handleValidation(MethodArgumentNotValidException ex) {
        String details = ex.getBindingResult().getFieldErrors().stream()
                .map(this::formatFieldError)
                .collect(Collectors.joining("; "));
        return buildError(details.isBlank() ? "Validation failed" : details, HttpStatus.BAD_REQUEST);
    }

    /**
     * Handles constraint violations on query or path parameters with HTTP 400.
     *
     * @param ex constraint violation exception
     * @return unified error response
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponseDto<Void>> handleConstraintViolation(ConstraintViolationException ex) {
        return buildError(ex.getMessage(), HttpStatus.BAD_REQUEST);
    }

    /**
     * Handles malformed JSON payloads or type mismatches with HTTP 400.
     *
     * @param ex parsing or type mismatch exception
     * @return unified error response
     */
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ApiResponseDto<Void>> handleUnreadable(Exception ex) {
        return buildError("Malformed request payload or parameter type", HttpStatus.BAD_REQUEST);
    }

    /**
     * Maps database integrity conflicts to HTTP 409.
     *
     * @param ex persistence constraint exception
     * @return unified conflict response
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponseDto<Void>> handleDataIntegrity(DataIntegrityViolationException ex) {
        return buildError("The request conflicts with existing data", HttpStatus.CONFLICT);
    }

    /**
     * Maps missing query parameters to HTTP 400.
     *
     * @param ex missing parameter exception
     * @return unified bad request response
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponseDto<Void>> handleMissingParameter(MissingServletRequestParameterException ex) {
        return buildError("Required request parameter is missing: " + ex.getParameterName(), HttpStatus.BAD_REQUEST);
    }

    /**
     * Maps unsupported HTTP methods to HTTP 405.
     *
     * @param ex unsupported method exception
     * @return unified method-not-allowed response
     */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponseDto<Void>> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex) {
        return buildError("HTTP method is not supported for this endpoint", HttpStatus.METHOD_NOT_ALLOWED);
    }

    /**
     * Maps missing static or API resources to HTTP 404.
     *
     * @param ex missing resource exception
     * @return unified not-found response
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiResponseDto<Void>> handleNoResource(NoResourceFoundException ex) {
        return buildError("Requested resource was not found", HttpStatus.NOT_FOUND);
    }

    /**
     * Handles unexpected server exceptions with HTTP 500.
     *
     * @param ex unexpected exception
     * @return unified error response
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponseDto<Void>> handleGeneric(Exception ex) {
        log.error("Unhandled request exception", ex);
        return buildError("An unexpected server error occurred", HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private String formatFieldError(FieldError error) {
        return error.getField() + ": " + error.getDefaultMessage();
    }

    private ResponseEntity<ApiResponseDto<Void>> buildError(String message, HttpStatus status) {
        return ResponseEntity.status(status).body(ApiResponseDto.error(message, status.value()));
    }
}
