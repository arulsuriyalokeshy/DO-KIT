package com.dokit.auth.service;

import com.dokit.auth.dto.AuthResponse;
import com.dokit.auth.dto.LoginRequest;
import com.dokit.auth.dto.RefreshTokenRequest;
import com.dokit.auth.dto.RegisterRequest;
import com.dokit.auth.dto.UserResponse;
import com.dokit.auth.entity.Role;
import com.dokit.auth.entity.User;
import com.dokit.auth.repository.UserRepository;
import com.dokit.auth.security.JwtService;
import com.dokit.common.exception.BadRequestException;
import com.dokit.common.exception.DuplicateResourceException;
import com.dokit.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private AuthenticationManager authenticationManager;
    @Mock
    private TokenBlacklistService tokenBlacklistService;

    @InjectMocks
    private AuthService authService;

    private User testUser;
    private UUID userId;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        testUser = User.builder()
                .id(userId)
                .email("alice@dokit.ai")
                .password("$2a$10$encodedPassword")
                .fullName("Alice Dev")
                .role(Role.USER)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    void register_shouldSaveUserAndReturnTokens() {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("Alice@dokit.ai");
        req.setPassword("secret1234");
        req.setFullName("Alice Dev");

        when(userRepository.existsByEmail("alice@dokit.ai")).thenReturn(false);
        when(passwordEncoder.encode("secret1234")).thenReturn("$2a$10$encodedPassword");
        when(userRepository.save(any(User.class))).thenReturn(testUser);
        when(jwtService.generateAccessToken(testUser)).thenReturn("access-jwt");
        when(jwtService.generateRefreshToken(testUser)).thenReturn("refresh-jwt");
        when(jwtService.getAccessTokenExpiration()).thenReturn(900000L);

        AuthResponse response = authService.register(req);

        assertEquals("access-jwt", response.getAccessToken());
        assertEquals("refresh-jwt", response.getRefreshToken());
        assertEquals("Bearer", response.getTokenType());
        assertNotNull(response.getUser());
        assertEquals("alice@dokit.ai", response.getUser().getEmail());
        verify(userRepository).save(any(User.class));
    }

    @Test
    void register_duplicateEmail_shouldThrowException() {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("alice@dokit.ai");
        req.setPassword("secret1234");
        req.setFullName("Alice Dev");

        when(userRepository.existsByEmail("alice@dokit.ai")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> authService.register(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void login_validCredentials_shouldReturnTokens() {
        LoginRequest req = new LoginRequest();
        req.setEmail("alice@dokit.ai");
        req.setPassword("secret1234");

        when(userRepository.findByEmail("alice@dokit.ai")).thenReturn(Optional.of(testUser));
        when(jwtService.generateAccessToken(testUser)).thenReturn("access-jwt");
        when(jwtService.generateRefreshToken(testUser)).thenReturn("refresh-jwt");
        when(jwtService.getAccessTokenExpiration()).thenReturn(900000L);

        AuthResponse response = authService.login(req);

        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        assertEquals("access-jwt", response.getAccessToken());
    }

    @Test
    void refreshToken_validToken_shouldReturnNewTokens() {
        RefreshTokenRequest req = new RefreshTokenRequest("valid-refresh");
        when(jwtService.validateToken("valid-refresh")).thenReturn(true);
        when(jwtService.isRefreshToken("valid-refresh")).thenReturn(true);
        when(tokenBlacklistService.isBlacklisted("valid-refresh")).thenReturn(false);
        when(jwtService.extractUsername("valid-refresh")).thenReturn("alice@dokit.ai");
        when(userRepository.findByEmail("alice@dokit.ai")).thenReturn(Optional.of(testUser));
        when(jwtService.generateAccessToken(testUser)).thenReturn("new-access");
        when(jwtService.generateRefreshToken(testUser)).thenReturn("new-refresh");

        AuthResponse response = authService.refreshToken(req);

        assertEquals("new-access", response.getAccessToken());
    }

    @Test
    void refreshToken_blacklisted_shouldThrowBadRequest() {
        RefreshTokenRequest req = new RefreshTokenRequest("revoked-refresh");
        when(jwtService.validateToken("revoked-refresh")).thenReturn(true);
        when(jwtService.isRefreshToken("revoked-refresh")).thenReturn(true);
        when(tokenBlacklistService.isBlacklisted("revoked-refresh")).thenReturn(true);

        assertThrows(BadRequestException.class, () -> authService.refreshToken(req));
    }

    @Test
    void logout_validBearerToken_shouldBlacklist() {
        when(jwtService.validateToken("tok123")).thenReturn(true);
        when(jwtService.extractExpiration("tok123"))
                .thenReturn(new Date(System.currentTimeMillis() + 60000));

        authService.logout("Bearer tok123");

        verify(tokenBlacklistService).blacklistToken(eq("tok123"), anyLong());
    }

    @Test
    void getCurrentUser_notFound_shouldThrowResourceNotFound() {
        when(userRepository.findByEmail("missing@dokit.ai")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> authService.getCurrentUser("missing@dokit.ai"));
    }

    @Test
    void getCurrentUser_found_shouldReturnUserResponse() {
        when(userRepository.findByEmail("alice@dokit.ai")).thenReturn(Optional.of(testUser));
        UserResponse response = authService.getCurrentUser("alice@dokit.ai");
        assertEquals(userId, response.getId());
        assertEquals(Role.USER, response.getRole());
    }
}
