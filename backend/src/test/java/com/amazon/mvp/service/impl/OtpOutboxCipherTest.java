package com.amazon.mvp.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.amazon.mvp.entity.OtpDeliveryOutbox;
import com.amazon.mvp.enums.OtpDeliveryReferenceType;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class OtpOutboxCipherTest {

    @Test
    void shouldEncryptOtpAndBindCiphertextToItsDeliveryMetadata() {
        OtpOutboxCipher cipher = new OtpOutboxCipher("test-jwt-secret-with-sufficient-entropy");
        OtpDeliveryOutbox record = new OtpDeliveryOutbox(
                "message-1", "buyer@example.test", "sign in", "pending-encryption",
                OtpDeliveryReferenceType.TWO_FACTOR_CHALLENGE, "challenge-1", "bcrypt-hash",
                LocalDateTime.now().plusMinutes(5), LocalDateTime.now());

        String encrypted = cipher.encrypt("123456", record);
        record.setEncryptedCode(encrypted);

        assertThat(encrypted).doesNotContain("123456");
        assertThat(cipher.decrypt(record)).isEqualTo("123456");
        record.setReferenceId("challenge-2");
        assertThatThrownBy(() -> cipher.decrypt(record))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("OTP outbox authentication failed");
    }

    @Test
    void shouldRejectMissingEncryptionKeyMaterial() {
        assertThatThrownBy(() -> new OtpOutboxCipher(" "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("OTP outbox encryption keys must contain at least 32 characters");
    }

    @Test
    void shouldDecryptLegacyRowsWhileEncryptingNewRowsWithRotatedKey() {
        String legacyMaterial = "test-jwt-secret-with-sufficient-entropy";
        String rotatedMaterial = "rotated-otp-outbox-key-with-sufficient-entropy";
        OtpOutboxCipher legacyCipher = new OtpOutboxCipher(legacyMaterial);
        OtpDeliveryOutbox legacyRow = newRecord("legacy-row");
        legacyRow.setEncryptedCode(legacyCipher.encrypt("123456", legacyRow));

        OtpOutboxCipher rotationCipher = new OtpOutboxCipher("key-2026", "key-2026:" + rotatedMaterial, legacyMaterial);
        assertThat(rotationCipher.decrypt(legacyRow)).isEqualTo("123456");

        OtpDeliveryOutbox rotatedRow = newRecord("rotated-row");
        rotatedRow.setEncryptedCode(rotationCipher.encrypt("654321", rotatedRow));
        assertThat(rotatedRow.getEncryptionKeyId()).isEqualTo("key-2026");
        assertThat(rotationCipher.decrypt(rotatedRow)).isEqualTo("654321");

        OtpOutboxCipher afterLegacyRemoval = new OtpOutboxCipher("key-2026", "key-2026:" + rotatedMaterial, "");
        assertThat(afterLegacyRemoval.decrypt(rotatedRow)).isEqualTo("654321");
        assertThatThrownBy(() -> afterLegacyRemoval.decrypt(legacyRow))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("OTP outbox encryption key is unavailable: legacy");
    }

    @Test
    void shouldRejectMissingActiveKeyAndConflictingLegacyKey() {
        assertThatThrownBy(() -> new OtpOutboxCipher("missing", "active-key:some-key-material-that-is-long-enough", "legacy-key-material-is-also-long-enough"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Active OTP outbox key ID is missing from the configured keyring");

        assertThatThrownBy(() -> new OtpOutboxCipher("legacy", "legacy:some-other-material-long-enough-for-check", "legacy-key-material-is-also-long-enough"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("OTP outbox keyring conflicts with the configured legacy key");
    }

    private OtpDeliveryOutbox newRecord(String id) {
        return new OtpDeliveryOutbox(
                id, "buyer@example.test", "sign in", "pending-encryption",
                OtpDeliveryReferenceType.TWO_FACTOR_CHALLENGE, "challenge-1", "bcrypt-hash",
                LocalDateTime.now().plusMinutes(5), LocalDateTime.now());
    }
}
