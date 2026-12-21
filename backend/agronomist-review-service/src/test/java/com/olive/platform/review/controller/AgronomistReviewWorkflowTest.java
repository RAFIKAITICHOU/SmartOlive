package com.olive.platform.review.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.olive.platform.review.dto.DiagnosisResultEvent;
import com.olive.platform.review.dto.ReviewDecisionRequest;
import com.olive.platform.review.dto.ReviewEvent;
import com.olive.platform.review.entity.ReviewDecision;
import com.olive.platform.review.service.AgronomistReviewService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AgronomistReviewWorkflowTest {

    private static final String TEST_SECRET =
            "b2xpdmUtZGlzZWFzZS1wbGF0Zm9ybS1zdXBlci1zZWN1cmUtand0LXNlY3JldC1rZXktMjAyNi1vbHYy";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AgronomistReviewService reviewService;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @Test
    void shouldQueueDiagnosisEnforceRoleAndPublishCorrectEvents() throws Exception {
        UUID diagnosisId = UUID.randomUUID();
        UUID rejectedDiagnosisId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();

        reviewService.handleDiagnosisCompleted(new DiagnosisResultEvent(
                UUID.randomUUID().toString(), "corr-1", "diagnosis.completed", "1.0", Instant.now(),
                diagnosisId, UUID.randomUUID(), UUID.randomUUID(), ownerId,
                "ABSTAINED", "peacock_spot", 0.42, "yolo11n-v1", null
        ));
        reviewService.handleDiagnosisCompleted(new DiagnosisResultEvent(
                UUID.randomUUID().toString(), "corr-2", "diagnosis.completed", "1.0", Instant.now(),
                rejectedDiagnosisId, UUID.randomUUID(), UUID.randomUUID(), ownerId,
                "COMPLETED", "psyllid", 0.71, "yolo11n-v1", null
        ));

        String farmerToken = buildToken(ownerId, "farmer@olive.ma", "ROLE_FARMER");
        String agroToken = buildToken(UUID.randomUUID(), "agro@olive.ma", "ROLE_AGRONOMIST");

        // Farmer cannot access validation queue or submit decisions (EF11)
        mockMvc.perform(get("/api/agronomist-reviews/queue")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerToken))
                .andExpect(status().isForbidden());

        // Agronomist sees pending queue with uncertain case flagged
        mockMvc.perform(get("/api/agronomist-reviews/queue")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agroToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].uncertain").value(true));

        // Agronomist submits CORRECTED decision -> publishes review.confirmed AND review.corrected
        ReviewDecisionRequest correctReq = new ReviewDecisionRequest(
                ReviewDecision.CORRECTED, "anthracnose", "HIGH", 45.0, "Lésions caractéristiques sur fruits");
        mockMvc.perform(post("/api/agronomist-reviews/" + diagnosisId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agroToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(correctReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("CORRECTED"))
                .andExpect(jsonPath("$.correctedDisease").value("anthracnose"));

        verify(rabbitTemplate).convertAndSend(eq("olive.events"), eq("review.confirmed"), any(ReviewEvent.class));
        verify(rabbitTemplate).convertAndSend(eq("olive.events"), eq("review.corrected"), any(ReviewEvent.class));

        // Agronomist rejects second diagnosis -> publishes review.rejected only (RG03)
        ReviewDecisionRequest rejectReq = new ReviewDecisionRequest(
                ReviewDecision.REJECTED, null, null, null, "Ombre sur feuille, reprendre photo");
        mockMvc.perform(post("/api/agronomist-reviews/" + rejectedDiagnosisId + "/decision")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agroToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rejectReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("REJECTED"));

        verify(rabbitTemplate).convertAndSend(eq("olive.events"), eq("review.rejected"), any(ReviewEvent.class));
        verify(rabbitTemplate, never()).convertAndSend(eq("olive.events"), eq("alert.created"), any(Object.class));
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
