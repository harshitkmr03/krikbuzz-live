package com.krikbuzz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.chat.SlidingWindowRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ContractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SlidingWindowRateLimiter rateLimiter;

    @BeforeEach
    void resetRateLimiter() {
        rateLimiter.reset();
    }

    @Test
    void healthEndpointMatchesContract() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void fullAuthRolePredictionsChatAndAiContractFlow() throws Exception {
        String fanEmail = "fan-" + System.nanoTime() + "@krikbuzz.live";

        // 1. Signup always assigns 'fan' role even if client attempts role='admin'
        MvcResult signupRes = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"Password123","name":"Test Fan","role":"admin"}
                                """.formatted(fanEmail)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.role").value("fan"))
                .andReturn();
        String fanToken = objectMapper.readTree(signupRes.getResponse().getContentAsString()).path("token").asText();

        // 2. Login returns valid Bearer token
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"Password123"}
                                """.formatted(fanEmail)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(fanEmail));

        // 3. Simulate endpoint is strictly admin-only (401 unauth, 403 fan, 200 admin)
        mockMvc.perform(post("/api/matches/demo/simulate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@krikbuzz.live","password":"Admin@12345"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("admin"))
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).path("token").asText();

        // 4. Fan places prediction for Over 2 (unlocked before Over 2 starts)
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":1,"over":2,"bucket":"6-10"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bucket").value("6-10"));

        // Duplicate prediction for same over is rejected (409)
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":1,"over":2,"bucket":"11+"}
                                """))
                .andExpect(status().isConflict());

        // 5. Admin simulates Over 1 (6 balls of 1 run) + Over 2 (6 balls of 1 run = 6 runs -> exact 10 pts!)
        for (int i = 0; i < 6; i++) {
            mockMvc.perform(post("/api/matches/demo/simulate")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"runs":1}
                                    """))
                    .andExpect(status().isOk());
        }

        // Now Over 2 has NOT started? Check after 1 ball of Over 2 it's locked!
        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"runs":1}
                                """))
                .andExpect(status().isOk());

        // Locked over rejects new prediction (409)
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":1,"over":2,"bucket":"0-5"}
                                """))
                .andExpect(status().isConflict());

        // Complete Over 2 (5 more runs of 1 = total 6 runs -> bucket 6-10 -> EXACT MATCH = 10 pts!)
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/matches/demo/simulate")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"runs":1}
                                    """))
                    .andExpect(status().isOk());
        }

        // Verify replay endpoint returns every ball after seq 5 strictly ascending
        MvcResult ballsRes = mockMvc.perform(get("/api/matches/demo/balls?since=5"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode balls = objectMapper.readTree(ballsRes.getResponse().getContentAsString()).path("balls");
        assertEquals(7, balls.size());
        assertEquals(6, balls.get(0).path("seq").asInt());
        assertEquals(12, balls.get(6).path("seq").asInt());

        // Verify live leaderboard awarded 10 points!
        mockMvc.perform(get("/api/matches/demo/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leaderboard[0].points").value(10))
                .andExpect(jsonPath("$.leaderboard[0].exactHits").value(1));

        // 6. Ask the Match answers grounded question & refuses out-of-scope question
        MvcResult askOk = mockMvc.perform(post("/api/matches/demo/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question":"Who is the top scorer?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grounded").value(true))
                .andExpect(jsonPath("$.refused").value(false))
                .andReturn();
        assertTrue(objectMapper.readTree(askOk.getResponse().getContentAsString()).path("answer").asText().contains("runs"));

        mockMvc.perform(post("/api/matches/demo/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"question":"What is the weather forecast tomorrow in Mumbai?"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refused").value(true));

        // 7. Chat moderation blocks abuse with HTTP 422
        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"you are a fucking idiot"}
                                """))
                .andExpect(status().isUnprocessableEntity());

        // 8. Chat rate limit blocks 6th message in 10s with HTTP 429 (moderation consumed slot 1, so 4 more pass, 6th fails)
        for (int i = 0; i < 4; i++) {
            mockMvc.perform(post("/api/matches/demo/chat")
                            .header("Authorization", "Bearer " + fanToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"text":"Great shot number %d!"}
                                    """.formatted(i)))
                    .andExpect(status().isCreated());
        }
        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"text":"Too fast spam message!"}
                                """))
                .andExpect(status().isTooManyRequests());

        // 9. Match loop reset preserves scored leaderboard points AND allows fresh Cycle #2 prediction for Over 1
        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"action":"reset"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scoreboard.cycleNumber").value(2));

        mockMvc.perform(get("/api/matches/demo/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leaderboard[0].points").value(10));

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":1,"over":1,"bucket":"11+"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cycleNumber").value(2));
    }
}
