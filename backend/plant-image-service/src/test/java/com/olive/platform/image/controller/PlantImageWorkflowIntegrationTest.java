package com.olive.platform.image.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.olive.platform.image.dto.CreateParcelRequest;
import com.olive.platform.image.dto.ImageUploadedEvent;
import com.olive.platform.image.service.ImageQualityServiceTest;
import com.olive.platform.image.service.ObjectStorageService;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PlantImageWorkflowIntegrationTest {

    private static final String TEST_SECRET =
            "b2xpdmUtZGlzZWFzZS1wbGF0Zm9ybS1zdXBlci1zZWN1cmUtand0LXNlY3JldC1rZXktMjAyNi1vbHYy";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ObjectStorageService objectStorageService;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @Test
    void shouldCreateParcelUploadValidImageAndBlockInvalidOrUnauthorizedAccess() throws Exception {
        UUID farmerAId = UUID.randomUUID();
        UUID farmerBId = UUID.randomUUID();
        UUID agronomistId = UUID.randomUUID();

        String farmerAToken = buildToken(farmerAId, "farmerA@olive.ma", "ROLE_FARMER");
        String farmerBToken = buildToken(farmerBId, "farmerB@olive.ma", "ROLE_FARMER");
        String agronomistToken = buildToken(agronomistId, "agro@olive.ma", "ROLE_AGRONOMIST");

        // 1. Farmer A creates a parcel
        CreateParcelRequest parcelReq = new CreateParcelRequest("Parcelle Nord", "Marrakech-Safi", "Picholine", 4.5);
        MvcResult parcelResult = mockMvc.perform(post("/api/parcels")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(parcelReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Parcelle Nord"))
                .andReturn();

        String parcelId = objectMapper.readTree(parcelResult.getResponse().getContentAsString()).get("id").asText();

        // 2. Farmer B cannot view Farmer A's parcel (RG04)
        mockMvc.perform(get("/api/parcels/" + parcelId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerBToken))
                .andExpect(status().isForbidden());

        // 3. Farmer A uploads an invalid/spoofed file -> INVALID_IMAGE, NO MinIO upload, NO RabbitMQ event (RG01)
        MockMultipartFile spoofedFile = new MockMultipartFile(
                "file", "fake.jpg", "image/jpeg", "not-an-image".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/plant-images")
                        .file(spoofedFile)
                        .param("parcelId", parcelId)
                        .param("organType", "LEAF")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerAToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.qualityStatus").value("INVALID_IMAGE"))
                .andExpect(jsonPath("$.rejectionReason").isNotEmpty());

        verify(objectStorageService, never()).upload(anyString(), any(), anyString());
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class));

        // 4. Farmer A uploads a sharp valid PNG -> VALID, uploaded to MinIO, image.uploaded event published
        byte[] validPng = createSharpPngBytes();
        MockMultipartFile validFile = new MockMultipartFile("file", "leaf.png", "image/png", validPng);
        MvcResult uploadResult = mockMvc.perform(multipart("/api/plant-images")
                        .file(validFile)
                        .param("parcelId", parcelId)
                        .param("organType", "LEAF")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerAToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.qualityStatus").value("VALID"))
                .andExpect(jsonPath("$.mimeType").value("image/png"))
                .andReturn();

        String imageId = objectMapper.readTree(uploadResult.getResponse().getContentAsString()).get("id").asText();
        verify(objectStorageService).upload(anyString(), any(byte[].class), eq("image/png"));
        verify(rabbitTemplate).convertAndSend(eq("olive.events"), eq("image.uploaded"), any(ImageUploadedEvent.class));

        // 5. Farmer B cannot access Farmer A's image; Agronomist can download it (EF05 / RG04)
        mockMvc.perform(get("/api/plant-images/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerBToken))
                .andExpect(status().isForbidden());

        when(objectStorageService.download(anyString())).thenReturn(validPng);
        mockMvc.perform(get("/api/plant-images/" + imageId + "/content")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + agronomistToken))
                .andExpect(status().isOk());
    }

    private byte[] createSharpPngBytes() throws Exception {
        return ImageQualityServiceTest.createTexturedPng(320, 320);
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
