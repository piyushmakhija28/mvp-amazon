package com.amazon.mvp.service.impl;

import com.amazon.mvp.entity.OtpDeliveryOutbox;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Encrypts short-lived OTP payloads before they enter the transactional outbox. */
@Component
class OtpOutboxCipher {

    private static final byte[] HKDF_SALT = "amazon-mvp:otp-outbox:v1".getBytes(StandardCharsets.UTF_8);
    private static final byte[] HKDF_INFO = "AES-256-GCM".getBytes(StandardCharsets.UTF_8);
    private static final int NONCE_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final String activeKeyId;
    private final Map<String, SecretKeySpec> keys;
    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired
    OtpOutboxCipher(
            @Value("${app.otp.outbox.active-key-id:legacy}") String activeKeyId,
            @Value("${app.otp.outbox.keyring:}") String configuredKeyring,
            @Value("${app.otp.outbox.encryption-key:${app.jwt.secret:}}") String legacyKeyMaterial) {
        if (activeKeyId == null || !activeKeyId.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new IllegalStateException("OTP outbox active key ID is invalid");
        }
        Map<String, String> keyMaterials = new HashMap<>();
        if (legacyKeyMaterial != null && !legacyKeyMaterial.isBlank()) {
            keyMaterials.put("legacy", legacyKeyMaterial);
        }
        if (configuredKeyring != null && !configuredKeyring.isBlank()) {
            for (String entry : configuredKeyring.split(",")) {
                int separator = entry.indexOf(':');
                if (separator <= 0 || separator == entry.length() - 1) {
                    throw new IllegalStateException("OTP outbox keyring entries must use key-id:key-material format");
                }
                String keyId = entry.substring(0, separator).trim();
                String keyMaterial = entry.substring(separator + 1).trim();
                if (!keyId.matches("[A-Za-z0-9_-]{1,64}") || keyMaterial.length() < 32) {
                    throw new IllegalStateException("OTP outbox keyring contains an invalid key ID or weak key");
                }
                String previous = keyMaterials.putIfAbsent(keyId, keyMaterial);
                if (previous != null && !previous.equals(keyMaterial)) {
                    throw new IllegalStateException("OTP outbox keyring conflicts with the configured legacy key");
                }
            }
        }
        if (keyMaterials.isEmpty() || keyMaterials.values().stream().anyMatch(material -> material.length() < 32)) {
            throw new IllegalStateException("OTP outbox encryption keys must contain at least 32 characters");
        }
        if (!keyMaterials.containsKey(activeKeyId)) {
            throw new IllegalStateException("Active OTP outbox key ID is missing from the configured keyring");
        }
        this.activeKeyId = activeKeyId;
        Map<String, SecretKeySpec> derivedKeys = new HashMap<>();
        keyMaterials.forEach((keyId, material) ->
                derivedKeys.put(keyId, new SecretKeySpec(deriveKey(material, keyId), "AES")));
        this.keys = Map.copyOf(derivedKeys);
    }

    /** Backward-compatible constructor used by focused cipher tests. */
    OtpOutboxCipher(String keyMaterial) {
        this("legacy", "", keyMaterial);
    }

    String encrypt(String code, OtpDeliveryOutbox outbox) {
        byte[] nonce = new byte[NONCE_BYTES];
        secureRandom.nextBytes(nonce);
        outbox.setEncryptionKeyId(activeKeyId);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, keys.get(activeKeyId), new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(associatedData(outbox, activeKeyId));
            byte[] encrypted = cipher.doFinal(code.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(ByteBuffer.allocate(nonce.length + encrypted.length)
                    .put(nonce).put(encrypted).array());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("OTP outbox encryption failed", exception);
        }
    }

    String decrypt(OtpDeliveryOutbox outbox) {
        byte[] payload;
        try {
            payload = Base64.getDecoder().decode(outbox.getEncryptedCode());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("OTP outbox payload is malformed", exception);
        }
        if (payload.length <= NONCE_BYTES) {
            throw new IllegalStateException("OTP outbox payload is truncated");
        }
        String keyId = outbox.getEncryptionKeyId() == null ? "legacy" : outbox.getEncryptionKeyId();
        SecretKeySpec key = keys.get(keyId);
        if (key == null) {
            throw new IllegalStateException("OTP outbox encryption key is unavailable: " + keyId);
        }
        byte[] nonce = java.util.Arrays.copyOfRange(payload, 0, NONCE_BYTES);
        byte[] encrypted = java.util.Arrays.copyOfRange(payload, NONCE_BYTES, payload.length);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, nonce));
            cipher.updateAAD(associatedData(outbox, keyId));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("OTP outbox authentication failed", exception);
        }
    }

    private byte[] associatedData(OtpDeliveryOutbox outbox, String keyId) {
        String data = outbox.getId() + "\n" + outbox.getRecipient() + "\n" + outbox.getPurpose() + "\n"
                + outbox.getReferenceType().name() + "\n" + outbox.getReferenceId();
        // Preserve the exact AAD used by V23 ciphertexts; include the key ID for all new key versions.
        if (!"legacy".equals(keyId)) {
            data += "\n" + keyId;
        }
        return data.getBytes(StandardCharsets.UTF_8);
    }

    private byte[] deriveKey(String material, String keyId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(HKDF_SALT, "HmacSHA256"));
            byte[] pseudorandomKey = mac.doFinal(material.getBytes(StandardCharsets.UTF_8));
            mac.init(new SecretKeySpec(pseudorandomKey, "HmacSHA256"));
            mac.update(HKDF_INFO);
            if (!"legacy".equals(keyId)) {
                mac.update((byte) ':');
                mac.update(keyId.getBytes(StandardCharsets.UTF_8));
            }
            mac.update((byte) 1);
            return mac.doFinal();
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("OTP outbox key derivation failed", exception);
        }
    }
}
