package com.amazon.mvp.constants;

/**
 * Shared validation message constants extended by inbound request Form classes.
 */
public abstract class ValidationMessageConstants {

    public static final String FIELD_REQUIRED = "Required field must not be null";
    public static final String FIELD_NOT_EMPTY = "Field must not be empty";
    public static final String FIELD_BLANK = "Field must not be blank";
    public static final String FIELD_TOO_LONG = "Field exceeds maximum allowed length";
    public static final String FIELD_TOO_SHORT = "Field is shorter than minimum allowed length";
    public static final String INVALID_EMAIL = "Email address format is invalid";
    public static final String INVALID_PATTERN = "Field value does not match required pattern";
    public static final String INVALID_VALUE = "Field value is outside allowed bounds";

    /**
     * Protected constructor for subclass extension by Form classes.
     */
    protected ValidationMessageConstants() {
    }
}
