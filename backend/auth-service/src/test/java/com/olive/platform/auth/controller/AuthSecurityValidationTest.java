package com.olive.platform.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.olive.platform.auth.dto.LoginRequest;
import com.olive.platform.auth.dto.RegisterRequest;
import com.olive.platform.auth.service.LoginAttemptService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Security & validation test suite covering TC02, TC03, TC04, TC05, TC09, TC10, TC26 and brute-force lockout.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthSecurityValidationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private LoginAttemptService loginAttemptService;

    @Value("${app.security.jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    void resetLockouts() {
        loginAttemptService.resetAll();
    }

    @Test
    void tc03_shouldRejectInvalidEmailWith400() throws Exception {
        RegisterRequest invalid = new RegisterRequest("Ali Farmer", "not-an-email", "StrongPass2026!");
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void tc09_shouldRejectDuplicateEmailWith409() throws Exception {
        String email = "dup." + UUID.randomUUID() + "@olive.ma";
        RegisterRequest req = new RegisterRequest("Khadija Farmer", email, "StrongPass2026!");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_RESOURCE"));
    }

    @Test
    void tc10_shouldRejectRoleMassAssignmentOnPublicRegister() throws Exception {
        String payload = """
                {
                  "fullName": "Escalation Attacker",
                  "email": "attacker.%s@olive.ma",
                  "password": "StrongPass2026!",
                  "role": "ROLE_ADMIN"
                }
                """.formatted(UUID.randomUUID());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void tc02_and_bruteForceLockoutAfterFiveFailedAttempts() throws Exception {
        String email = "bruteforce." + UUID.randomUUID() + "@olive.ma";
        RegisterRequest req = new RegisterRequest("Test Farmer", email, "StrongPass2026!");
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());

        LoginRequest wrong = new LoginRequest(email, "WrongPassword!");
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(wrong)))
                    .andExpect(status().isUnauthorized());
        }

        // 6th attempt must be blocked with 429 Too Many Requests even with correct password
        LoginRequest validAfterLock = new LoginRequest(email, "StrongPass2026!");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validAfterLock)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }

    @Test
    void tc04_and_tc05_shouldRejectExpiredAndInvalidSignatureJwt() throws Exception {
        SecretKey validKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
        String expired = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .claim("email", "expired@olive.ma")
                .claim("role", "ROLE_FARMER")
                .issuedAt(Date.from(Instant.now().minusSeconds(120)))
                .expiration(Date.from(Instant.now().minusSeconds(10)))
                .signWith(validKey)
                .compact();

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        String wrongSecret = "d3Jvbmctc2VjcmV0LWtleS1mb3Itc2lnbmF0dXJlLXRlc3RpbmctMjAyNi1vbHYyLXNtYXJ0b2xpdmU=";
        SecretKey badKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(wrongSecret));
        String badSig = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .claim("email", "admin@olive-platform.ma")
                .claim("role", "ROLE_ADMIN")
                .issuedAt(Date.from(Instant.now()))
                .expiration(Date.from(Instant.now().plusSeconds(600)))
                .signWith(badKey)
                .compact();

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + badSig))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tc26_shouldSafelyRejectSqlInjectionPayloadInLogin() throws Exception {
        LoginRequest sqli = new LoginRequest("admin@olive-platform.ma' OR '1'='1", "anything");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(sqli)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}
