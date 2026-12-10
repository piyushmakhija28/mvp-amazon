package com.amazon.mvp.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when authentication credentials are missing, invalid, or expired (HTTP 401).
 */
public class UnauthorizedException extends DomainException {

    private static final long serialVersionUID = 1L;

    /**
     * Constructs a new UnauthorizedException with a detail message.
     *
     * @param message descriptive error message
     */
    public UnauthorizedException(String message) {
        super(message, HttpStatus.UNAUTHORIZED.value());
    }
}
