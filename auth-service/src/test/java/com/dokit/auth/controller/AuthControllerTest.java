package com.dokit.auth.controller;

import com.dokit.auth.dto.AuthResponse;
import com.dokit.auth.dto.LoginRequest;
import com.dokit.auth.dto.RegisterRequest;
import com.dokit.auth.dto.UserResponse;
import com.dokit.auth.entity.Role;
import com.dokit.auth.security.CustomUserDetailsService;
import com.dokit.auth.security.JwtService;
import com.dokit.auth.service.AuthService;
import com.dokit.auth.service.TokenBlacklistService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;
    @MockitoBean
    private TokenBlacklistService tokenBlacklistService;

    @Test
    void register_validInput_shouldReturn201() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("test@dokit.ai");
        req.setPassword("password123");
        req.setFullName("Test User");

        AuthResponse authResponse = AuthResponse.builder()
                .accessToken("acc")
                .refreshToken("ref")
                .expiresIn(900000L)
                .user(UserResponse.builder()
                        .id(UUID.randomUUID())
                        .email("test@dokit.ai")
                        .fullName("Test User")
                        .role(Role.USER)
                        .build())
                .build();

        when(authService.register(any(RegisterRequest.class))).thenReturn(authResponse);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("acc"));
    }

    @Test
    void register_invalidEmail_shouldReturn400() throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setEmail("not-an-email");
        req.setPassword("short");
        req.setFullName("");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void login_validInput_shouldReturn200() throws Exception {
        LoginRequest req = new LoginRequest();
        req.setEmail("test@dokit.ai");
        req.setPassword("password123");

        when(authService.login(any(LoginRequest.class)))
                .thenReturn(AuthResponse.builder().accessToken("acc").refreshToken("ref").expiresIn(900000L).build());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("acc"));
    }
}
