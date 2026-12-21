package com.olive.platform.alert.controller;

import com.olive.platform.alert.dto.AlertCreatedEvent;
import com.olive.platform.alert.dto.ReviewConfirmedEvent;
import com.olive.platform.alert.service.PlantHealthAlertService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.fasterxml.jackson.databind.ObjectMapper;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlantHealthAlertWorkflowTest {

    private static final String TEST_SECRET =
            "b2xpdmUtZGlzZWFzZS1wbGF0Zm9ybS1zdXBlci1zZWN1cmUtand0LXNlY3JldC1rZXktMjAyNi1vbHYy";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PlantHealthAlertService alertService;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @Test
    void shouldCreateSingleAlertAfterHumanConfirmationEnforceOwnershipAndAllowAck() throws Exception {
        UUID farmerAId = UUID.randomUUID();
        UUID farmerBId = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();

        ReviewConfirmedEvent confirmedEvent = new ReviewConfirmedEvent(
                UUID.randomUUID().toString(), "corr-alert-1", "review.confirmed", "1.0", Instant.now(),
                reviewId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                farmerAId, UUID.randomUUID(), "CONFIRMED",
                "peacock_spot", "peacock_spot", 0.88, "CRITICAL", 70.0, "yolo11n-v1", "Traitement cuprique recommandé"
        );

        // Process twice -> idempotent, only ONE alert created and ONE alert.created published (R06)
        alertService.handleReviewConfirmed(confirmedEvent);
        alertService.handleReviewConfirmed(confirmedEvent);

        // Non-confirmed event -> ignored (RG03)
        alertService.handleReviewConfirmed(new ReviewConfirmedEvent(
                UUID.randomUUID().toString(), "corr-alert-2", "review.confirmed", "1.0", Instant.now(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                farmerAId, UUID.randomUUID(), "REJECTED",
                "psyllid", "psyllid", 0.50, "LOW", 10.0, "yolo11n-v1", "Rejeté"
        ));

        verify(rabbitTemplate, times(1))
                .convertAndSend(eq("olive.events"), eq("alert.created"), any(AlertCreatedEvent.class));

        String farmerAToken = buildToken(farmerAId, "farmerA@olive.ma", "ROLE_FARMER");
        String farmerBToken = buildToken(farmerBId, "farmerB@olive.ma", "ROLE_FARMER");

        MvcResult listRes = mockMvc.perform(get("/api/alerts")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].priorityLevel").value("CRITICAL"))
                .andExpect(jsonPath("$[0].disease").value("peacock_spot"))
                .andReturn();

        String alertId = objectMapper.readTree(listRes.getResponse().getContentAsString()).get(0).get("id").asText();

        // Farmer B cannot view Farmer A's alert (RG04)
        mockMvc.perform(get("/api/alerts/" + alertId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerBToken))
                .andExpect(status().isForbidden());

        // Farmer A acknowledges the alert
        mockMvc.perform(patch("/api/alerts/" + alertId + "/acknowledge")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));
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
