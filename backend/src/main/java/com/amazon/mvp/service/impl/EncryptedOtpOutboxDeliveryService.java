package com.amazon.mvp.service.impl;

import com.amazon.mvp.entity.OtpDeliveryOutbox;
import com.amazon.mvp.enums.OtpDeliveryReferenceType;
import com.amazon.mvp.service.OtpDeliveryRequest;
import com.amazon.mvp.service.OtpDeliveryService;
import com.amazon.mvp.repository.OtpDeliveryOutboxRepository;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Persists encrypted OTP mail work in the caller's challenge transaction. */
@Service
@Profile("prod")
class EncryptedOtpOutboxDeliveryService implements OtpDeliveryService {

    private static final long MAX_TTL_SECONDS = 600;

    private final OtpDeliveryOutboxRepository outboxRepository;
    private final OtpOutboxCipher cipher;

    EncryptedOtpOutboxDeliveryService(OtpDeliveryOutboxRepository outboxRepository, OtpOutboxCipher cipher) {
        this.outboxRepository = outboxRepository;
        this.cipher = cipher;
    }

    @Override
    @Transactional
    public void send(OtpDeliveryRequest request) {
        if (request == null || request.recipient() == null || request.recipient().isBlank()
                || request.recipient().length() > 254 || request.purpose() == null
                || request.purpose().isBlank() || request.purpose().length() > 32
                || request.code() == null || !request.code().matches("[0-9]{6}")
                || request.expiresInSeconds() < 1 || request.expiresInSeconds() > MAX_TTL_SECONDS
                || request.referenceType() == null || request.referenceId() == null
                || request.referenceId().isBlank() || request.referenceId().length() > 64
                || request.expectedCodeHash() == null || request.expectedCodeHash().isBlank()
                || request.expectedCodeHash().length() > 100) {
            throw new IllegalArgumentException("Invalid OTP outbox delivery request");
        }

        LocalDateTime now = LocalDateTime.now();
        String id = UUID.randomUUID().toString();
        OtpDeliveryOutbox outbox = new OtpDeliveryOutbox(
                id,
                request.recipient().trim(),
                request.purpose().trim(),
                "pending-encryption",
                request.referenceType(),
                request.referenceId(),
                request.expectedCodeHash(),
                now.plusSeconds(request.expiresInSeconds()),
                now);
        outbox.setEncryptedCode(cipher.encrypt(request.code(), outbox));
        outboxRepository.save(outbox);
    }
}
