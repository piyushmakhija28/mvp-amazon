package com.amazon.mvp.exception;

/** Indicates that a required OTP could not be delivered; the enclosing transaction must be rolled back. */
public class OtpDeliveryException extends ApplicationException {

    private static final long serialVersionUID = 1L;

    public OtpDeliveryException(Throwable cause) {
        super("Verification code delivery is temporarily unavailable", 503, cause);
    }
}
