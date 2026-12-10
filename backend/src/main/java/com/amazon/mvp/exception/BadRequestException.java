package com.amazon.mvp.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when client input violates business or request constraints (HTTP 400).
 */
public class BadRequestException extends DomainException {

    private static final long serialVersionUID = 1L;

    /**
     * Constructs a new BadRequestException with a detail message.
     *
     * @param message descriptive error message
     */
    public BadRequestException(String message) {
        super(message, HttpStatus.BAD_REQUEST.value());
    }
}
