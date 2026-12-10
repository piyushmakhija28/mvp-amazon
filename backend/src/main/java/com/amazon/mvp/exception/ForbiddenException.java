package com.amazon.mvp.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when an authenticated user lacks permission for an operation (HTTP 403).
 */
public class ForbiddenException extends DomainException {

    private static final long serialVersionUID = 1L;

    /**
     * Constructs a new ForbiddenException with a detail message.
     *
     * @param message descriptive error message
     */
    public ForbiddenException(String message) {
        super(message, HttpStatus.FORBIDDEN.value());
    }
}
