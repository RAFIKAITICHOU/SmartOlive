package com.olive.platform.review.controller;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AgronomistReviewControllerSecurityTest {

    private static final String TEST_SECRET =
            "b2xpdmUtZGlzZWFzZS1wbGF0Zm9ybS1zdXBlci1zZWN1cmUtand0LXNlY3JldC1rZXktMjAyNi1vbHYy";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldRejectUnauthenticatedStatusRequest() throws Exception {
        mockMvc.perform(get("/api/agronomist-reviews/status"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldAllowAuthorizedAdminStatusRequest() throws Exception {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
        String token = Jwts.builder()
                .subject(UUID.randomUUID().toString())
                .claim("email", "admin@olive.ma")
                .claim("role", "ROLE_ADMIN")
                .claim("tokenType", "ACCESS")
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(key)
                .compact();

        mockMvc.perform(get("/api/agronomist-reviews/status")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("agronomist-review-service"))
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
