package com.amazon.mvp.dto;

import java.io.Serializable;

/** Public, non-secret payment capabilities used to render the matching checkout experience. */
public record PaymentConfigurationDto(boolean razorpayEnabled) implements Serializable {}
