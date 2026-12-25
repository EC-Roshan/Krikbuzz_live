package com.krikbuzz.live.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.live.TestcontainersConfiguration;
import com.krikbuzz.live.ai.AiDtos.CommentaryAiResult;
import com.krikbuzz.live.ai.AiDtos.IntentClassificationResult;
import com.krikbuzz.live.match.MatchDtos.BallDto;
import com.krikbuzz.live.match.MatchService;
import com.krikbuzz.live.scoring.DeliveryCommand;
import org.junit.jupiter.api.BeforeEach;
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
class AiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MatchService matchService;

    @Autowired
    private CommentaryWorker commentaryWorker;

    @Autowired
    private CommentaryRepository commentaryRepository;

    @MockitoBean
    private AiProvider aiProvider;

    @BeforeEach
    void setUp() {
        matchService.ensureDemoMatchInitialized();
    }

    @Test
    void commentaryWorkerAndAskEndpointUseVerifiedDatabaseFacts() throws Exception {
        BallDto ball = matchService.advanceMatch("demo", DeliveryCommand.runs(4), false).orElseThrow();
        when(aiProvider.generateCommentary(any())).thenReturn(
                new CommentaryAiResult("4 runs scored on delivery " + ball.deliveryNo() + "!", "mock", "mock-model")
        );

        commentaryWorker.processPendingJobs();
        assertThat(commentaryRepository.findByMatchIdAndBallSeqGreaterThanOrderByBallSeqAsc("demo", ball.seq() - 1))
                .isNotEmpty();

        MvcResult signup = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"askfan@example.test","password":"StrongPassword123","name":"Ask Fan"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(signup.getResponse().getContentAsString()).get("token").asString();

        when(aiProvider.classifyQuestionIntent("What is the current score?"))
                .thenReturn(new IntentClassificationResult(MatchQuestionIntent.CURRENT_SCORE, null, null));

        mockMvc.perform(post("/api/matches/demo/ask")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the current score?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").isNotEmpty());

        mockMvc.perform(get("/api/matches/demo/commentary?since=" + (ball.seq() - 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ballSeq").value(ball.seq()));
    }
}
