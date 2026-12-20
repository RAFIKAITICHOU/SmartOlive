package com.olive.platform.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.olive.platform.auth.dto.AdminCreateUserRequest;
import com.olive.platform.auth.dto.LoginRequest;
import com.olive.platform.auth.dto.RegisterRequest;
import com.olive.platform.auth.entity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void shouldEnforceJwtAuthenticationAndRbacRoles() throws Exception {
        // 1. Unauthenticated access to /api/auth/me must return 401
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        // 2. Farmer registers and gets ROLE_FARMER access token
        RegisterRequest registerReq = new RegisterRequest(
                "Hassan El Idrissi",
                "hassan.farmer@olive.ma",
                "OlivePass2026!"
        );
        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("ROLE_FARMER"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        JsonNode registerJson = objectMapper.readTree(registerResult.getResponse().getContentAsString());
        String farmerToken = registerJson.get("accessToken").asText();

        // 3. Farmer accesses /api/auth/me -> 200 OK
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("hassan.farmer@olive.ma"));

        // 4. Farmer tries to access admin endpoint -> 403 Forbidden
        mockMvc.perform(get("/api/auth/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + farmerToken))
                .andExpect(status().isForbidden());

        // 5. Bootstrapped admin logs in and provisions an agronomist -> 201 Created
        LoginRequest adminLogin = new LoginRequest("admin@olive-platform.ma", "Admin@2026!");
        MvcResult adminLoginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("ROLE_ADMIN"))
                .andReturn();

        String adminToken = objectMapper.readTree(adminLoginResult.getResponse().getContentAsString())
                .get("accessToken").asText();

        AdminCreateUserRequest createAgronomist = new AdminCreateUserRequest(
                "Dr. Salma Bennani",
                "salma.agro@olive.ma",
                "AgroSecure2026!",
                Role.ROLE_AGRONOMIST
        );
        mockMvc.perform(post("/api/auth/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createAgronomist)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ROLE_AGRONOMIST"));
    }
}
