package com.amazon.mvp.dto;

import java.io.Serializable;
import lombok.Builder;
import lombok.Getter;

/** Browser checkout parameters. Contains the public key ID only; never a provider secret. */
@Getter
@Builder
public class RazorpayCheckoutDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String keyId;
    private String orderId;
    private long amount;
    private String currency;
    private String merchantName;
    private String description;
    private String prefillName;
    private String prefillEmail;
    private String prefillContact;
}
