package com.strrs.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String accessToken;

    @BeforeEach
    void login() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"user@strrs.local","password":"User@123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("user@strrs.local"))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        accessToken = body.path("accessToken").asText();
        assertThat(accessToken).isNotBlank();
    }

    @Test
    void rejectsBadCredentials() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"user@strrs.local","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectsAuthenticatedEndpoints() throws Exception {
        mockMvc.perform(get("/api/profile")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/ai/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scenario":"I crossed a red light on a bike."}
                                """))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/logout")).andExpect(status().isOk());
    }

    @Test
    void servesPublicRuleAndSignCatalogues() throws Exception {
        mockMvc.perform(get("/api/rules").param("q", "helmet"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").isNumber());

        mockMvc.perform(get("/api/signs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(15));
    }

    @Test
    void reasonsAboutHelmetScenarioWithDatabasePenalty() throws Exception {
        mockMvc.perform(post("/api/ai/ask")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scenario":"I rode a motorcycle without a helmet to the market yesterday."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verdict").value("ILLEGAL"))
                .andExpect(jsonPath("$.confidenceScore").isNumber())
                .andExpect(jsonPath("$.applicableRules").isArray())
                .andExpect(jsonPath("$.primaryPenalty.violationName").value("Riding without a helmet"))
                .andExpect(jsonPath("$.primaryPenalty.firstOffenceFine").value(1000.00));
    }

    @Test
    void answersOutOfScopeQuestionsWithoutInventingRules() throws Exception {
        mockMvc.perform(post("/api/ai/ask")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scenario":"Explain the history of the French Revolution in detail."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verdict").value("UNCERTAIN"))
                .andExpect(jsonPath("$.outOfScope").value(true))
                .andExpect(jsonPath("$.applicableRules").isEmpty());
    }

    @Test
    void rejectsTooShortScenarios() throws Exception {
        mockMvc.perform(post("/api/ai/ask")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scenario":"red"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void checksVehicleSpecificPenalty() throws Exception {
        mockMvc.perform(get("/api/violations/check")
                        .param("violationId", "4")
                        .param("vehicleType", "TWO_WHEELER")
                        .param("offence", "FIRST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fine").value(1000.00))
                .andExpect(jsonPath("$.ruleSection").value("194C"));
    }

    @Test
    void adminReviewWritesReadableAuditLog() throws Exception {
        MvcResult created = mockMvc.perform(post("/api/reports")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ruleId":4,"reportType":"OUTDATED_PENALTY","description":"Please verify this fine against the latest state notification."}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long reportId = objectMapper.readTree(created.getResponse().getContentAsString()).path("id").asLong();

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@strrs.local","password":"Admin@123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
                .path("accessToken").asText();

        mockMvc.perform(put("/api/admin/reports/" + reportId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"RESOLVED","adminResponse":"Verified against the current notification."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        mockMvc.perform(get("/api/admin/audit-logs").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].action").value("UPDATE_REPORT"))
                .andExpect(jsonPath("$.content[0].details").value("Status RESOLVED"));
    }

    @Test
    void adminAnalyticsRequiresAdminRole() throws Exception {
        mockMvc.perform(get("/api/admin/analytics").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isForbidden());

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@strrs.local","password":"Admin@123"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
                .path("accessToken").asText();

        mockMvc.perform(get("/api/admin/analytics").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRules").value(22))
                .andExpect(jsonPath("$.totalSigns").value(15));
    }

    @Test
    void deletingHistoryWithFeedbackSucceedsOnBothSchemas() throws Exception {
        MvcResult ask = mockMvc.perform(post("/api/ai/ask")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scenario":"I rode a motorcycle without a helmet to the market yesterday."}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long queryId = objectMapper.readTree(ask.getResponse().getContentAsString()).path("id").asLong();

        mockMvc.perform(post("/api/feedback")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"queryId":%d,"rating":5,"isHelpful":true,"comment":"Helpful walkthrough check."}
                                """.formatted(queryId)))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/history/" + queryId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/history/" + queryId)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void clearingHistoryWithFeedbackSucceedsOnBothSchemas() throws Exception {
        MvcResult ask = mockMvc.perform(post("/api/ai/ask")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scenario":"I parked my car on a footpath near the market."}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        long queryId = objectMapper.readTree(ask.getResponse().getContentAsString()).path("id").asLong();

        mockMvc.perform(post("/api/feedback")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"queryId":%d,"rating":4,"isHelpful":true}
                                """.formatted(queryId)))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/history")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/history")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }
}
