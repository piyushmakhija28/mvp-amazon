package com.amazon.mvp.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when a requested domain resource cannot be found (HTTP 404).
 */
public class ResourceNotFoundException extends DomainException {

    private static final long serialVersionUID = 1L;

    /**
     * Constructs a new ResourceNotFoundException with a detail message.
     *
     * @param message descriptive error message
     */
    public ResourceNotFoundException(String message) {
        super(message, HttpStatus.NOT_FOUND.value());
    }
}
