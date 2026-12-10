package com.amazon.mvp.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when an operation conflicts with existing state such as duplicate keys or insufficient stock (HTTP 409).
 */
public class BusinessConflictException extends DomainException {

    private static final long serialVersionUID = 1L;

    /**
     * Constructs a new BusinessConflictException with a detail message.
     *
     * @param message descriptive error message
     */
    public BusinessConflictException(String message) {
        super(message, HttpStatus.CONFLICT.value());
    }
}
