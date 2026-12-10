package com.amazon.mvp.service.impl;

import com.amazon.mvp.service.OtpDeliveryService;
import com.amazon.mvp.service.OtpDeliveryRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/** Local/test adapter; local profiles surface the OTP through their explicitly enabled development hint. */
@Service
@Profile({"dev", "test"})
class LocalOtpDeliveryService implements OtpDeliveryService {

    @Override
    public void send(OtpDeliveryRequest request) {
        // Development and test profiles use their explicit devOtpHint response contract.
    }
}
