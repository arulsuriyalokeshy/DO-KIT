package com.dokit.gateway.util;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class JwtUtilTest {

    private static final String SECRET = "dokit-jwt-secret-key-that-is-at-least-256-bits-long-for-hs256";
    private JwtUtil jwtUtil;
    private SecretKey signingKey;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", SECRET);
        jwtUtil.init();
        signingKey = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void validateToken_validToken_shouldReturnTrueAndExtractClaims() {
        String token = Jwts.builder()
                .subject("alice@dokit.ai")
                .claim("userId", "user-uuid-123")
                .claim("role", "ADMIN")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60000))
                .signWith(signingKey)
                .compact();

        assertTrue(jwtUtil.validateToken(token));
        assertEquals("alice@dokit.ai", jwtUtil.extractUsername(token));
        assertEquals("user-uuid-123", jwtUtil.extractUserId(token));
        assertEquals("ADMIN", jwtUtil.extractRole(token));
    }

    @Test
    void validateToken_expiredOrTampered_shouldReturnFalse() {
        String expired = Jwts.builder()
                .subject("alice@dokit.ai")
                .expiration(new Date(System.currentTimeMillis() - 1000))
                .signWith(signingKey)
                .compact();

        assertFalse(jwtUtil.validateToken(expired));
        assertFalse(jwtUtil.validateToken("invalid.token.here"));
    }
}
