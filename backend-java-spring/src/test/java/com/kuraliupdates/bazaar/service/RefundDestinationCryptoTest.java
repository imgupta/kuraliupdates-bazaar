package com.kuraliupdates.bazaar.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RefundDestinationCryptoTest {
    @Test
    void encryptsAndDecryptsRefundDestinationWithoutStoringPlaintext() {
        RefundDestinationCrypto crypto = new RefundDestinationCrypto(
                new MockEnvironment().withProperty("app.jwt.secret", "test-secret-with-at-least-32-characters-123456789"),
                new ObjectMapper());
        Map<String,String> destination = Map.of(
                "accountHolderName", "Synthetic Buyer",
                "accountNumber", "123456789012",
                "ifsc", "TEST0000123");
        String encrypted = crypto.encrypt(destination);
        assertNotEquals(destination.get("accountNumber"), encrypted);
        assertFalse(encrypted.contains(destination.get("accountNumber")));
        assertEquals(destination, crypto.decrypt(encrypted));
    }

    @Test
    void rejectsTamperedCiphertext() {
        RefundDestinationCrypto crypto = new RefundDestinationCrypto(
                new MockEnvironment().withProperty("app.jwt.secret", "test-secret-with-at-least-32-characters-123456789"),
                new ObjectMapper());
        String encrypted = crypto.encrypt(Map.of("upiId", "synthetic@bank"));
        int index = 18;
        char changed = encrypted.charAt(index) == 'A' ? 'B' : 'A';
        String tampered = encrypted.substring(0, index) + changed + encrypted.substring(index + 1);
        assertThrows(IllegalStateException.class, () -> crypto.decrypt(tampered));
    }
}
