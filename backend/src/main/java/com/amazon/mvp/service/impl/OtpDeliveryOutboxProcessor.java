package com.amazon.mvp.service.impl;

import com.amazon.mvp.entity.OtpDeliveryOutbox;
import com.amazon.mvp.enums.OtpDeliveryReferenceType;
import com.amazon.mvp.enums.OtpDeliveryStatus;
import com.amazon.mvp.enums.PaymentStatus;
import com.amazon.mvp.repository.PaymentTransactionRepository;
import com.amazon.mvp.repository.TwoFactorChallengeRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** At-least-once OTP email dispatcher with expiring claims, bounded retries, and no SMTP in DB transactions. */
@Component
@Profile("prod")
@Slf4j
public class OtpDeliveryOutboxProcessor {

    private static final int TERMINAL_RETENTION_DAYS = 7;

    private final OtpOutboxStateService stateService;
    private final OtpOutboxCipher cipher;
    private final SmtpOtpDeliveryService smtp;
    private final TwoFactorChallengeRepository challengeRepository;
    private final PaymentTransactionRepository paymentRepository;

    public OtpDeliveryOutboxProcessor(
            OtpOutboxStateService stateService,
            OtpOutboxCipher cipher,
            SmtpOtpDeliveryService smtp,
            TwoFactorChallengeRepository challengeRepository,
            PaymentTransactionRepository paymentRepository) {
        this.stateService = stateService;
        this.cipher = cipher;
        this.smtp = smtp;
        this.challengeRepository = challengeRepository;
        this.paymentRepository = paymentRepository;
    }

    @Scheduled(fixedDelayString = "${app.notifications.email.outbox.poll-interval-ms:5000}")
    public void processPending() {
        LocalDateTime now = LocalDateTime.now();
        List<String> claimedIds = stateService.claimBatch(now);
        for (String id : claimedIds) {
            processOne(id);
        }
        stateService.cleanupTerminal(now.minusDays(TERMINAL_RETENTION_DAYS));
    }

    private void processOne(String id) {
        OtpDeliveryOutbox outbox = stateService.get(id);
        if (outbox == null || outbox.getStatus() != OtpDeliveryStatus.PROCESSING) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        if (!outbox.getExpiresAt().isAfter(now) || !challengeIsCurrent(outbox, now)) {
            stateService.markExpired(id);
            return;
        }

        try {
            String code = cipher.decrypt(outbox);
            long remainingSeconds = Math.max(1, Duration.between(now, outbox.getExpiresAt()).toSeconds());
            smtp.send(outbox.getRecipient(), outbox.getPurpose(), code, remainingSeconds);
            stateService.markDelivered(id, LocalDateTime.now());
        } catch (MailException exception) {
            boolean permanent = exception instanceof MailAuthenticationException || exception instanceof MailParseException;
            stateService.markFailure(id, exception.getClass().getSimpleName(), permanent, LocalDateTime.now());
            log.warn("OTP email delivery attempt failed outboxId={} purpose={} failureType={} permanent={}",
                    id, outbox.getPurpose(), exception.getClass().getSimpleName(), permanent);
        } catch (RuntimeException exception) {
            stateService.markFailure(id, exception.getClass().getSimpleName(), true, LocalDateTime.now());
            log.error("OTP outbox processing failed outboxId={} purpose={} failureType={}",
                    id, outbox.getPurpose(), exception.getClass().getSimpleName());
        }
    }

    private boolean challengeIsCurrent(OtpDeliveryOutbox outbox, LocalDateTime now) {
        if (outbox.getReferenceType() == OtpDeliveryReferenceType.TWO_FACTOR_CHALLENGE) {
            return challengeRepository.findById(outbox.getReferenceId())
                    .filter(challenge -> !challenge.isConsumed() && !challenge.isLocked())
                    .filter(challenge -> challenge.getExpiresAt().isAfter(now))
                    .filter(challenge -> challenge.getOtpHash().equals(outbox.getExpectedCodeHash()))
                    .isPresent();
        }
        if (outbox.getReferenceType() == OtpDeliveryReferenceType.PAYMENT_TRANSACTION) {
            return paymentRepository.findByTransactionId(outbox.getReferenceId())
                    .filter(payment -> payment.getStatus() == PaymentStatus.OTP_REQUIRED)
                    .filter(payment -> payment.getOtpExpiresAt() != null && payment.getOtpExpiresAt().isAfter(now))
                    .filter(payment -> payment.getOtpHash().equals(outbox.getExpectedCodeHash()))
                    .isPresent();
        }
        return false;
    }
}
