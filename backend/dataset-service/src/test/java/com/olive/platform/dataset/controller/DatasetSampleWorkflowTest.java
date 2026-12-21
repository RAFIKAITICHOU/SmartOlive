package com.olive.platform.dataset.controller;

import com.olive.platform.dataset.dto.ReviewCorrectedEvent;
import com.olive.platform.dataset.service.DatasetSampleService;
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

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DatasetSampleWorkflowTest {

    private static final String TEST_SECRET =
            "b2xpdmUtZGlzZWFzZS1wbGF0Zm9ybS1zdXBlci1zZWN1cmUtand0LXNlY3JldC1rZXktMjAyNi1vbHYy";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DatasetSampleService datasetSampleService;

    @Test
    void shouldStoreCorrectedAnnotationIdempotentlyAndExportCsv() throws Exception {
        String eventId = UUID.randomUUID().toString();
        ReviewCorrectedEvent event = new ReviewCorrectedEvent(
                eventId, "corr-ds-1", "review.corrected", "1.0", Instant.now(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), UUID.randomUUID(), "CORRECTED",
                "peacock_spot", "black_scale", 0.61, "MEDIUM", 25.0, "yolo11n-v1", "Correction experte"
        );

        datasetSampleService.handleReviewCorrected(event);
        datasetSampleService.handleReviewCorrected(event); // Duplicate ignored

        String farmerToken = buildToken(UUID.randomUUID(), "farmer@olive.ma", "ROLE_FARMER");
        String agroToken = buildToken(UUID.randomUUID(), "agro@olive.ma", "ROLE_AGRONOMIST");

        mockMvc.perform(get("/api/dataset/samples")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/dataset/samples")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agroToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].originalPrediction").value("peacock_spot"))
                .andExpect(jsonPath("$[0].correctedLabel").value("black_scale"));

        mockMvc.perform(get("/api/dataset/export")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agroToken))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("peacock_spot,black_scale")));
    }

    private String buildToken(UUID userId, String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
        return Jwts.builder()
                .subject(userId.toString())
                .claim("email", email)
                .claim("role", role)
                .claim("tokenType", "ACCESS")
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(300)))
                .signWith(key)
                .compact();
    }
}
