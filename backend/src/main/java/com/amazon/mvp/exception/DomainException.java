package com.amazon.mvp.exception;

/**
 * Base class for business and domain-level exceptions mapped to 4xx HTTP responses.
 */
public abstract class DomainException extends ApplicationException {

    private static final long serialVersionUID = 1L;

    /**
     * Constructs a DomainException with detail message and HTTP status code.
     *
     * @param message    error message
     * @param httpStatus HTTP status code
     */
    protected DomainException(String message, int httpStatus) {
        super(message, httpStatus);
    }
}
