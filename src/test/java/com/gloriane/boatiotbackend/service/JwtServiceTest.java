package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.entity.Role;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-123";

    private final JwtService jwt = new JwtService(SECRET, 60_000);

    @Test
    void generatedToken_isValid_andContainsUsername() {
        String token = jwt.generateToken("anna", Role.ADMIN);

        assertTrue(jwt.isValid(token));
        assertEquals("anna", jwt.extractUsername(token));
    }

    @Test
    void tokenSignedWithOtherSecret_isInvalid() {
        JwtService other = new JwtService("another-secret-another-secret-another-1", 60_000);

        assertFalse(jwt.isValid(other.generateToken("anna", Role.ADMIN)));
    }

    @Test
    void expiredToken_isInvalid() {
        JwtService expired = new JwtService(SECRET, -1_000);

        assertFalse(jwt.isValid(expired.generateToken("anna", Role.ADMIN)));
    }

    @Test
    void garbage_isInvalid() {
        assertFalse(jwt.isValid("not-a-token"));
    }
}
