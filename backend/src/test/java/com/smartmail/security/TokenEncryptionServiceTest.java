package com.smartmail.security;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class TokenEncryptionServiceTest {
    @Test
    void encryptsAndDecryptsWithHexKeyUsingRandomIv() {
        String hexKey = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        TokenEncryptionService service = new TokenEncryptionService(hexKey);

        String c1 = service.encrypt("refresh-token-value");
        String c2 = service.encrypt("refresh-token-value");

        assertNotNull(c1);
        assertNotEquals(c1, c2);
        assertEquals("refresh-token-value", service.decrypt(c1));
        assertEquals("refresh-token-value", service.decrypt(c2));
    }

    @Test
    void encryptsAndDecryptsWithBase64Key() {
        byte[] raw = new byte[32];
        for (int i = 0; i < 32; i++) raw[i] = (byte) i;
        TokenEncryptionService service = new TokenEncryptionService(Base64.getEncoder().encodeToString(raw));

        String encrypted = service.encrypt("secret-access-token");
        assertEquals("secret-access-token", service.decrypt(encrypted));
    }

    @Test
    void throwsServiceUnavailableWhenUnconfigured() {
        TokenEncryptionService service = new TokenEncryptionService("");
        assertFalse(service.isConfigured());
        var ex = assertThrows(ResponseStatusException.class, () -> service.encrypt("token"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
    }
}
