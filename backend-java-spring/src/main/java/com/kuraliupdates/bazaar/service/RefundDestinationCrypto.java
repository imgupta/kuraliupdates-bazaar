package com.kuraliupdates.bazaar.service;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

@Service
public class RefundDestinationCrypto {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final SecretKeySpec key;
    private final ObjectMapper mapper;

    public RefundDestinationCrypto(Environment environment, ObjectMapper mapper) {
        String rootSecret = environment.getRequiredProperty("app.jwt.secret");
        if (rootSecret == null || rootSecret.length() < 32) {
            throw new IllegalStateException("app.jwt.secret must contain at least 32 characters for refund destination encryption");
        }
        this.mapper = mapper;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(rootSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            this.key = new SecretKeySpec(mac.doFinal("KuraliUpdates/SellerOrderRefundDestination/AES-GCM/v1".getBytes(StandardCharsets.UTF_8)), "AES");
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to derive refund destination encryption key", ex);
        }
    }

    public String encrypt(Map<String, String> destination) {
        try {
            byte[] iv = new byte[12];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] ciphertext = cipher.doFinal(mapper.writeValueAsBytes(destination));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(ByteBuffer.allocate(iv.length + ciphertext.length).put(iv).put(ciphertext).array());
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to encrypt refund destination", ex);
        }
    }

    public String version(String ciphertext, Object updatedAt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] value = (ciphertext + "|" + String.valueOf(updatedAt)).getBytes(StandardCharsets.UTF_8);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest.digest(value));
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to derive refund destination version", ex);
        }
    }

    public Map<String, String> decrypt(String value) {
        try {
            byte[] packed = Base64.getUrlDecoder().decode(value);
            if (packed.length < 29) throw new IllegalArgumentException("Invalid encrypted refund destination");
            ByteBuffer buffer = ByteBuffer.wrap(packed);
            byte[] iv = new byte[12];
            buffer.get(iv);
            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
            return mapper.readValue(cipher.doFinal(ciphertext), new TypeReference<Map<String, String>>() {});
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to decrypt refund destination", ex);
        }
    }
}
