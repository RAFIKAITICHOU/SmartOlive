package com.olive.platform.notification.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.olive.platform.notification.dto.AlertCreatedEvent;
import com.olive.platform.notification.service.UserNotificationService;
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
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationWorkflowTest {

    private static final String TEST_SECRET =
            "b2xpdmUtZGlzZWFzZS1wbGF0Zm9ybS1zdXBlci1zZWN1cmUtand0LXNlY3JldC1rZXktMjAyNi1vbHYy";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserNotificationService notificationService;

    @Test
    void shouldDispatchUniqueNotificationEnforceOwnerAndMarkRead() throws Exception {
        UUID farmerAId = UUID.randomUUID();
        UUID farmerBId = UUID.randomUUID();
        String eventId = UUID.randomUUID().toString();

        AlertCreatedEvent alertEvent = new AlertCreatedEvent(
                eventId, "corr-notif-1", "alert.created", "1.0", Instant.now(),
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                farmerAId, "peacock_spot", 0.62, "HIGH", "Intervention recommandée"
        );

        notificationService.handleAlertCreated(alertEvent);
        notificationService.handleAlertCreated(alertEvent); // Duplicate ignored

        String farmerAToken = buildToken(farmerAId, "farmerA@olive.ma", "ROLE_FARMER");
        String farmerBToken = buildToken(farmerBId, "farmerB@olive.ma", "ROLE_FARMER");

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));

        MvcResult listRes = mockMvc.perform(get("/api/notifications")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("ALERT_CONFIRMED"))
                .andReturn();

        String notifId = objectMapper.readTree(listRes.getResponse().getContentAsString()).get(0).get("id").asText();

        // Farmer B cannot mark Farmer A's notification as read
        mockMvc.perform(patch("/api/notifications/" + notifId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerBToken))
                .andExpect(status().isForbidden());

        // Farmer A marks notification as read
        mockMvc.perform(patch("/api/notifications/" + notifId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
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
