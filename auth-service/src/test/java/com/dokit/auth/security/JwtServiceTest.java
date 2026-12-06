package com.dokit.auth.security;

import com.dokit.auth.entity.Role;
import com.dokit.auth.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;
    private User user;
    private UserDetails userDetails;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey",
                "dokit-jwt-secret-key-that-is-at-least-256-bits-long-for-hs256");
        ReflectionTestUtils.setField(jwtService, "accessTokenExpiration", 900000L);
        ReflectionTestUtils.setField(jwtService, "refreshTokenExpiration", 604800000L);

        user = User.builder()
                .id(UUID.randomUUID())
                .email("bob@dokit.ai")
                .fullName("Bob Builder")
                .password("encoded")
                .role(Role.USER)
                .build();

        userDetails = new org.springframework.security.core.userdetails.User(
                user.getEmail(), user.getPassword(),
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
    }

    @Test
    void generateAccessToken_shouldContainSubjectAndUserIdClaim() {
        String token = jwtService.generateAccessToken(user);

        assertNotNull(token);
        assertEquals("bob@dokit.ai", jwtService.extractUsername(token));
        assertEquals(user.getId().toString(), jwtService.extractUserId(token));
        assertTrue(jwtService.isTokenValid(token, userDetails));
        assertFalse(jwtService.isRefreshToken(token));
    }

    @Test
    void generateRefreshToken_shouldBeMarkedAsRefreshType() {
        String refreshToken = jwtService.generateRefreshToken(user);

        assertTrue(jwtService.validateToken(refreshToken));
        assertTrue(jwtService.isRefreshToken(refreshToken));
    }

    @Test
    void expiredToken_shouldBeRejected() {
        ReflectionTestUtils.setField(jwtService, "accessTokenExpiration", -1000L);
        String expired = jwtService.generateAccessToken(user);

        assertFalse(jwtService.validateToken(expired));
        assertFalse(jwtService.isTokenValid(expired, userDetails));
    }
}
