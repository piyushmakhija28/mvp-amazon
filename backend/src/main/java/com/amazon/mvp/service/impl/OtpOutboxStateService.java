package com.amazon.mvp.service.impl;

import com.amazon.mvp.entity.OtpDeliveryOutbox;
import com.amazon.mvp.enums.OtpDeliveryStatus;
import com.amazon.mvp.repository.OtpDeliveryOutboxRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Short database transactions for claiming and completing outbox work; SMTP is always called outside them. */
@Service
class OtpOutboxStateService {

    private static final int CLAIM_BATCH_SIZE = 20;
    private static final int CLEANUP_BATCH_SIZE = 500;
    private static final int MAX_ATTEMPTS = 5;

    private final OtpDeliveryOutboxRepository repository;

    OtpOutboxStateService(OtpDeliveryOutboxRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public List<String> claimBatch(LocalDateTime now) {
        repository.findExpiredForUpdate(
                        List.of(OtpDeliveryStatus.PENDING, OtpDeliveryStatus.PROCESSING),
                        now,
                        PageRequest.of(0, CLEANUP_BATCH_SIZE))
                .forEach(row -> {
                    row.setStatus(OtpDeliveryStatus.EXPIRED);
                    row.setLeaseUntil(null);
                });

        List<OtpDeliveryOutbox> rows = repository.findDueForUpdate(
                OtpDeliveryStatus.PENDING,
                OtpDeliveryStatus.PROCESSING,
                now,
                PageRequest.of(0, CLAIM_BATCH_SIZE));
        for (OtpDeliveryOutbox row : rows) {
            row.setStatus(OtpDeliveryStatus.PROCESSING);
            row.setLeaseUntil(now.plusSeconds(60));
        }
        return rows.stream().map(OtpDeliveryOutbox::getId).toList();
    }

    @Transactional(readOnly = true)
    public OtpDeliveryOutbox get(String id) {
        return repository.findById(id).orElse(null);
    }

    @Transactional
    public void markDelivered(String id, LocalDateTime now) {
        repository.findByIdForUpdate(id).ifPresent(row -> {
            if (row.getStatus() != OtpDeliveryStatus.PROCESSING) {
                return;
            }
            row.setLeaseUntil(null);
            if (!row.getExpiresAt().isAfter(now)) {
                row.setStatus(OtpDeliveryStatus.EXPIRED);
                return;
            }
            row.setStatus(OtpDeliveryStatus.DELIVERED);
            row.setDeliveredAt(now);
            row.setLastFailureType(null);
        });
    }

    @Transactional
    public void markExpired(String id) {
        repository.findByIdForUpdate(id).ifPresent(row -> {
            if (row.getStatus() == OtpDeliveryStatus.PROCESSING || row.getStatus() == OtpDeliveryStatus.PENDING) {
                row.setStatus(OtpDeliveryStatus.EXPIRED);
                row.setLeaseUntil(null);
            }
        });
    }

    @Transactional
    public void markFailure(String id, String failureType, boolean permanent, LocalDateTime now) {
        repository.findByIdForUpdate(id).ifPresent(row -> {
            if (row.getStatus() != OtpDeliveryStatus.PROCESSING) {
                return;
            }
            int attempts = Math.min(MAX_ATTEMPTS, row.getAttemptCount() + 1);
            row.setAttemptCount(attempts);
            row.setLastFailureType(failureType == null ? "Unknown" : failureType.substring(0, Math.min(100, failureType.length())));
            row.setLeaseUntil(null);
            if (!row.getExpiresAt().isAfter(now)) {
                row.setStatus(OtpDeliveryStatus.EXPIRED);
            } else if (permanent || attempts >= MAX_ATTEMPTS) {
                row.setStatus(OtpDeliveryStatus.FAILED);
            } else {
                long retryDelaySeconds = Math.min(15L << Math.min(attempts - 1, 3), 120L);
                row.setNextAttemptAt(now.plusSeconds(retryDelaySeconds));
                row.setStatus(OtpDeliveryStatus.PENDING);
            }
        });
    }

    @Transactional
    public int cleanupTerminal(LocalDateTime cutoff) {
        List<String> ids = repository.findOldTerminalIds(
                List.of(OtpDeliveryStatus.DELIVERED, OtpDeliveryStatus.EXPIRED, OtpDeliveryStatus.FAILED),
                cutoff,
                PageRequest.of(0, CLEANUP_BATCH_SIZE));
        repository.deleteAllByIdInBatch(ids);
        return ids.size();
    }
}
