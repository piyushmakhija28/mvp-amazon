package com.amazon.mvp.entity;

import com.amazon.mvp.enums.OtpDeliveryReferenceType;
import com.amazon.mvp.enums.OtpDeliveryStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Encrypted, expiring OTP mail command persisted in the same transaction as its challenge. */
@Entity
@Table(name = "otp_delivery_outbox")
@Getter
@Setter
@NoArgsConstructor
public class OtpDeliveryOutbox extends BaseAuditEntity {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "recipient", nullable = false, length = 254)
    private String recipient;

    @Column(name = "purpose", nullable = false, length = 32)
    private String purpose;

    /** Base64-encoded AES-GCM nonce and ciphertext; raw OTP digits are never persisted. */
    @Column(name = "encrypted_code", nullable = false, length = 128)
    private String encryptedCode;

    /** Stable key identifier allows a deployment to retain old keys while new rows use a rotated key. */
    @Column(name = "encryption_key_id", nullable = false, length = 64)
    private String encryptionKeyId = "legacy";

    @Enumerated(EnumType.STRING)
    @Column(name = "reference_type", nullable = false, length = 32)
    private OtpDeliveryReferenceType referenceType;

    @Column(name = "reference_id", nullable = false, length = 64)
    private String referenceId;

    /** BCrypt hash of the current OTP; compared with challenge state to suppress stale resend mail. */
    @Column(name = "expected_code_hash", nullable = false, length = 100)
    private String expectedCodeHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private OtpDeliveryStatus status;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "next_attempt_at", nullable = false)
    private LocalDateTime nextAttemptAt;

    @Column(name = "lease_until")
    private LocalDateTime leaseUntil;

    @Column(name = "last_failure_type", length = 100)
    private String lastFailureType;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    public OtpDeliveryOutbox(
            String id,
            String recipient,
            String purpose,
            String encryptedCode,
            OtpDeliveryReferenceType referenceType,
            String referenceId,
            String expectedCodeHash,
            LocalDateTime expiresAt,
            LocalDateTime now) {
        this.id = id;
        this.recipient = recipient;
        this.purpose = purpose;
        this.encryptedCode = encryptedCode;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.expectedCodeHash = expectedCodeHash;
        this.expiresAt = expiresAt;
        this.status = OtpDeliveryStatus.PENDING;
        this.attemptCount = 0;
        this.nextAttemptAt = now;
    }
}
