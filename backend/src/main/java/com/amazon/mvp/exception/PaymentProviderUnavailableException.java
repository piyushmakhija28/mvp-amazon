package com.amazon.mvp.exception;

import org.springframework.http.HttpStatus;

/** A configured payment provider could not complete an operation safely. */
public class PaymentProviderUnavailableException extends ApplicationException {

    private static final long serialVersionUID = 1L;

    public PaymentProviderUnavailableException(String message, Throwable cause) {
        super(message, HttpStatus.SERVICE_UNAVAILABLE.value(), cause);
    }
}
