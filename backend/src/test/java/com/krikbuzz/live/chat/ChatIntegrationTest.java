package com.krikbuzz.live.chat;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.live.TestcontainersConfiguration;
import com.krikbuzz.live.ai.AiProvider;
import com.krikbuzz.live.ai.ModerationResult;
import com.krikbuzz.live.ai.ModerationResult.Category;
import com.krikbuzz.live.ai.ModerationResult.Decision;
import com.krikbuzz.live.exception.ServiceUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class ChatIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AiProvider aiProvider;

    @Test
    void enforcesAuthModerationRateLimitAndApprovedHistory() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(post("/api/matches/demo/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Hello\"}"))
                .andExpect(status().isUnauthorized());

        MvcResult signup = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"chatfan@example.test","password":"StrongPassword123","name":"Chat Fan"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(signup.getResponse().getContentAsString()).get("token").asString();

        // 1. Approved message -> 201
        when(aiProvider.moderate(any())).thenReturn(
                new ModerationResult(Decision.APPROVE, Category.NONE, "ok", "mock-test")
        );
        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Great batting!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Chat Fan"))
                .andExpect(jsonPath("$.text").value("Great batting!"));

        // 2. Abusive message -> 422 (counts toward rate limit)
        when(aiProvider.moderate(any())).thenReturn(
                new ModerationResult(Decision.BLOCK, Category.ABUSE, "abusive", "mock-test")
        );
        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"abusive text\"}"))
                .andExpect(status().is(422));

        // 3. Provider outage -> 503 (counts toward rate limit)
        when(aiProvider.moderate(any())).thenThrow(
                new ServiceUnavailableException("MODERATION_UNAVAILABLE", "outage")
        );
        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"third attempt\"}"))
                .andExpect(status().isServiceUnavailable());

        // 4 & 5. Two more attempts allowed -> 201
        doReturn(new ModerationResult(Decision.APPROVE, Category.NONE, "ok", "mock-test"))
                .when(aiProvider).moderate(any());
        for (int i = 0; i < 2; i++) {
            mockMvc.perform(post("/api/matches/demo/chat")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\"safe " + i + "\"}"))
                    .andExpect(status().isCreated());
        }

        // 6. Sixth attempt within 10s -> 429 with Retry-After
        mockMvc.perform(post("/api/matches/demo/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"sixth attempt\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));

        // History contains only the 3 approved messages
        mockMvc.perform(get("/api/matches/demo/chat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(3));
    }
}
