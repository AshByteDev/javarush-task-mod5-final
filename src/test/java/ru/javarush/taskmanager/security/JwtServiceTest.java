package ru.javarush.taskmanager.security;

import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String TEST_SECRET =
            "dGVzdC1qd3Qtc2VjcmV0LWtleS1mb3ItdW5pdC10ZXN0cy1taW5pbXVtLTMyLWJ5dGVz";

    private JwtService jwtService;
    private UserDetails userDetails;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(TEST_SECRET, 3600000L);
        userDetails = new User("student", "encoded-password", List.of(() -> "ROLE_USER"));
    }

    @Test
    void generateTokenAndExtractUsername() {
        String token = jwtService.generateToken(userDetails);

        assertNotNull(token);
        assertEquals("student", jwtService.extractUsername(token));
        assertTrue(jwtService.isTokenValid(token, userDetails));
    }

    @Test
    void isTokenValidReturnsFalseForAnotherUser() {
        String token = jwtService.generateToken(userDetails);
        UserDetails otherUser = new User("other", "pass", List.of(() -> "ROLE_USER"));

        assertFalse(jwtService.isTokenValid(token, otherUser));
    }

    @Test
    void expiredTokenThrowsExpiredJwtException() {
        JwtService expiredJwtService = new JwtService(TEST_SECRET, -1000L);
        String token = expiredJwtService.generateToken(userDetails);

        assertThrows(ExpiredJwtException.class, () -> expiredJwtService.isTokenValid(token, userDetails));
    }
}
