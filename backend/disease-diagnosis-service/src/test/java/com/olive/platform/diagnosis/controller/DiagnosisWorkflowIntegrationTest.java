package com.olive.platform.diagnosis.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.olive.platform.diagnosis.dto.CreateDiagnosisRequest;
import com.olive.platform.diagnosis.dto.DiagnosisRequestedEvent;
import com.olive.platform.diagnosis.dto.ImageUploadedEvent;
import com.olive.platform.diagnosis.entity.KnownImage;
import com.olive.platform.diagnosis.repository.KnownImageRepository;
import com.olive.platform.diagnosis.service.DiagnosisOrchestratorService;
import com.olive.platform.diagnosis.service.InferenceWorkerGateway;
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
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DiagnosisWorkflowIntegrationTest {

    private static final String TEST_SECRET =
            "b2xpdmUtZGlzZWFzZS1wbGF0Zm9ybS1zdXBlci1zZWN1cmUtand0LXNlY3JldC1rZXktMjAyNi1vbHYy";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DiagnosisOrchestratorService orchestratorService;

    @Autowired
    private KnownImageRepository knownImageRepository;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @MockitoBean
    private InferenceWorkerGateway inferenceWorkerGateway;

    @Test
    void shouldCreatePendingDiagnosisIdempotentlyAndEnforceOwnershipAndQualityRules() throws Exception {
        UUID farmerAId = UUID.randomUUID();
        UUID farmerBId = UUID.randomUUID();
        UUID parcelId = UUID.randomUUID();
        UUID validImageId = UUID.randomUUID();

        String farmerAToken = buildToken(farmerAId, "farmerA@olive.ma", "ROLE_FARMER");
        String farmerBToken = buildToken(farmerBId, "farmerB@olive.ma", "ROLE_FARMER");

        // Simulate image.uploaded event arriving from plant-image-service
        orchestratorService.handleImageUploaded(new ImageUploadedEvent(
                UUID.randomUUID().toString(),
                "corr-upload-1",
                "image.uploaded",
                "1.0",
                Instant.now(),
                validImageId,
                parcelId,
                farmerAId,
                "parcels/" + parcelId + "/" + validImageId + ".png",
                "LEAF",
                "VALID",
                0.88
        ));

        CreateDiagnosisRequest request = new CreateDiagnosisRequest(validImageId);

        // 1. Farmer A requests diagnosis -> 202 Accepted (PENDING) + publishes diagnosis.requested
        MvcResult first = mockMvc.perform(post("/api/disease-diagnoses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerAToken)
                        .header("Idempotency-Key", "idem-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.imageId").value(validImageId.toString()))
                .andReturn();

        String firstDiagnosisId = objectMapper.readTree(first.getResponse().getContentAsString()).get("id").asText();

        // 2. Repeating same Idempotency-Key returns same diagnosisId without duplicating RabbitMQ event
        MvcResult second = mockMvc.perform(post("/api/disease-diagnoses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerAToken)
                        .header("Idempotency-Key", "idem-key-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted())
                .andReturn();

        String secondDiagnosisId = objectMapper.readTree(second.getResponse().getContentAsString()).get("id").asText();
        assertThat(secondDiagnosisId).isEqualTo(firstDiagnosisId);
        verify(rabbitTemplate, times(1))
                .convertAndSend(eq("olive.events"), eq("diagnosis.requested"), any(DiagnosisRequestedEvent.class));

        // 3. Farmer B cannot view Farmer A's diagnosis (RG04)
        mockMvc.perform(get("/api/disease-diagnoses/" + firstDiagnosisId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerBToken))
                .andExpect(status().isForbidden());

        // 4. Attempting to diagnose an INVALID_IMAGE is rejected with 422 Unprocessable Entity (RG01)
        UUID invalidImageId = UUID.randomUUID();
        knownImageRepository.save(new KnownImage(
                invalidImageId, parcelId, farmerAId, "rejected/img", "LEAF", "INVALID_IMAGE", 0.1));

        mockMvc.perform(post("/api/disease-diagnoses")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateDiagnosisRequest(invalidImageId))))
                .andExpect(status().isUnprocessableEntity());
    }

    private String buildToken(UUID userId, String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(TEST_SECRET));
        return Jwts.builder()
                .subject(userId.toString())
                .claim("email", email)
                .claim("role", role)
                .claim("tokenType", "ACCESS")
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(3600)))
                .signWith(key)
                .compact();
    }
}
