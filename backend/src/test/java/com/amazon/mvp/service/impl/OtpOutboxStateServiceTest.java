package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.amazon.mvp.entity.OtpDeliveryOutbox;
import com.amazon.mvp.enums.OtpDeliveryReferenceType;
import com.amazon.mvp.enums.OtpDeliveryStatus;
import com.amazon.mvp.repository.OtpDeliveryOutboxRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("OTP outbox state unit tests")
class OtpOutboxStateServiceTest {

    private final OtpDeliveryOutboxRepository repository = mock(OtpDeliveryOutboxRepository.class);
    private final OtpOutboxStateService service = new OtpOutboxStateService(repository);

    @Test
    @DisplayName("should schedule bounded exponential retry after a transient delivery failure")
    void shouldScheduleTransientRetry() {
        LocalDateTime now = LocalDateTime.now();
        OtpDeliveryOutbox row = row(now.plusMinutes(4), OtpDeliveryStatus.PROCESSING);
        given(repository.findByIdForUpdate("outbox-1")).willReturn(Optional.of(row));

        service.markFailure("outbox-1", "MailSendException", false, now);

        assertThat(row.getStatus()).isEqualTo(OtpDeliveryStatus.PENDING);
        assertThat(row.getAttemptCount()).isEqualTo(1);
        assertThat(row.getNextAttemptAt()).isEqualTo(now.plusSeconds(15));
        assertThat(row.getLeaseUntil()).isNull();
        assertThat(row.getLastFailureType()).isEqualTo("MailSendException");
    }

    @Test
    @DisplayName("should dead-letter permanent failures and stop after the fifth transient failure")
    void shouldDeadLetterPermanentAndExhaustedFailures() {
        LocalDateTime now = LocalDateTime.now();
        OtpDeliveryOutbox permanent = row(now.plusMinutes(4), OtpDeliveryStatus.PROCESSING);
        given(repository.findByIdForUpdate("permanent")).willReturn(Optional.of(permanent));
        service.markFailure("permanent", "MailAuthenticationException", true, now);
        assertThat(permanent.getStatus()).isEqualTo(OtpDeliveryStatus.FAILED);

        OtpDeliveryOutbox exhausted = row(now.plusMinutes(4), OtpDeliveryStatus.PROCESSING);
        exhausted.setAttemptCount(4);
        given(repository.findByIdForUpdate("exhausted")).willReturn(Optional.of(exhausted));
        service.markFailure("exhausted", "MailSendException", false, now);
        assertThat(exhausted.getStatus()).isEqualTo(OtpDeliveryStatus.FAILED);
        assertThat(exhausted.getAttemptCount()).isEqualTo(5);
    }

    @Test
    @DisplayName("should expire an OTP instead of retrying after its TTL")
    void shouldExpireFailureAfterTtl() {
        LocalDateTime now = LocalDateTime.now();
        OtpDeliveryOutbox row = row(now.minusNanos(1), OtpDeliveryStatus.PROCESSING);
        given(repository.findByIdForUpdate("expired")).willReturn(Optional.of(row));

        service.markFailure("expired", "MailSendException", false, now);

        assertThat(row.getStatus()).isEqualTo(OtpDeliveryStatus.EXPIRED);
        assertThat(row.getAttemptCount()).isEqualTo(1);
        assertThat(row.getLeaseUntil()).isNull();
    }

    @Test
    @DisplayName("should not mutate a row if it is no longer owned by a processor")
    void shouldIgnoreFailureForNonProcessingRow() {
        LocalDateTime now = LocalDateTime.now();
        OtpDeliveryOutbox row = row(now.plusMinutes(4), OtpDeliveryStatus.DELIVERED);
        given(repository.findByIdForUpdate("done")).willReturn(Optional.of(row));

        service.markFailure("done", "MailSendException", false, now);

        assertThat(row.getStatus()).isEqualTo(OtpDeliveryStatus.DELIVERED);
        assertThat(row.getAttemptCount()).isZero();
    }

    private OtpDeliveryOutbox row(LocalDateTime expiresAt, OtpDeliveryStatus status) {
        OtpDeliveryOutbox row = new OtpDeliveryOutbox(
                "outbox", "user@example.test", "sign in", "ciphertext", OtpDeliveryReferenceType.TWO_FACTOR_CHALLENGE,
                "challenge", "hash", expiresAt, expiresAt.minusMinutes(1));
        row.setStatus(status);
        row.setLeaseUntil(expiresAt.minusSeconds(30));
        return row;
    }
}
