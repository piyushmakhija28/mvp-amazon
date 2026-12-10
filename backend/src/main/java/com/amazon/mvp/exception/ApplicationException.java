package com.amazon.mvp.exception;

/**
 * Base runtime exception carrying an HTTP status code for centralized error translation.
 */
public abstract class ApplicationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int httpStatus;

    /**
     * Constructs an ApplicationException with detail message and HTTP status code.
     *
     * @param message    error message
     * @param httpStatus HTTP status code
     */
    protected ApplicationException(String message, int httpStatus) {
        super(message);
        this.httpStatus = httpStatus;
    }

    /**
     * Constructs an ApplicationException with detail message, HTTP status code, and root cause.
     *
     * @param message    error message
     * @param httpStatus HTTP status code
     * @param cause      underlying throwable
     */
    protected ApplicationException(String message, int httpStatus, Throwable cause) {
        super(message, cause);
        this.httpStatus = httpStatus;
    }

    /**
     * Returns the HTTP status code associated with this exception.
     *
     * @return HTTP status code
     */
    public int getHttpStatus() {
        return httpStatus;
    }
}
