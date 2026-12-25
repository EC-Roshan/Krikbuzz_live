package com.krikbuzz.live.prediction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.live.TestcontainersConfiguration;
import com.krikbuzz.live.match.MatchService;
import com.krikbuzz.live.scoring.DeliveryCommand;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class PredictionAndLeaderboardIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MatchService matchService;

    @BeforeEach
    void setUp() {
        matchService.ensureDemoMatchInitialized();
    }

    @Test
    void concurrentDuplicatePredictionsAndOverSettlementUpdateLeaderboard() throws Exception {
        MvcResult signup = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"predfan@example.test","password":"StrongPassword123","name":"Pred Fan"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String token = objectMapper.readTree(signup.getResponse().getContentAsString()).get("token").asString();

        // Start over 1 so over 2 is OPEN
        matchService.advanceMatch("demo", DeliveryCommand.runs(1), false);

        // Concurrent duplicate predictions for over 2 by same fan: only 1 succeeds (201), others get 409
        ExecutorService pool = Executors.newFixedThreadPool(4);
        List<Callable<Integer>> calls = List.of(
                () -> submitPredictionStatus(token, 1, 2, "6-10"),
                () -> submitPredictionStatus(token, 1, 2, "6-10"),
                () -> submitPredictionStatus(token, 1, 2, "6-10"),
                () -> submitPredictionStatus(token, 1, 2, "6-10")
        );
        List<Future<Integer>> results = pool.invokeAll(calls);
        pool.shutdown();

        List<Integer> statuses = results.stream().map(f -> {
            try { return f.get(); } catch (Exception e) { throw new RuntimeException(e); }
        }).toList();
        assertThat(statuses.stream().filter(s -> s == 201).count()).isEqualTo(1);
        assertThat(statuses.stream().filter(s -> s == 409).count()).isEqualTo(3);

        // Complete over 1 (5 more legal balls), then complete over 2 with 7 runs (bucket 6-10 -> 10 pts)
        for (int i = 0; i < 5; i++) {
            matchService.advanceMatch("demo", DeliveryCommand.dot(), false);
        }
        matchService.advanceMatch("demo", DeliveryCommand.runs(4), false); // locks over 2
        // Locked over 2 now rejects new predictions
        assertThat(submitPredictionStatus(token, 1, 2, "0-5")).isEqualTo(409);

        matchService.advanceMatch("demo", DeliveryCommand.runs(3), false);
        for (int i = 0; i < 4; i++) {
            matchService.advanceMatch("demo", DeliveryCommand.dot(), false);
        }

        mockMvc.perform(get("/api/matches/demo/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].name").value("Pred Fan"))
                .andExpect(jsonPath("$.entries[0].points").value(10))
                .andExpect(jsonPath("$.entries[0].rank").value(1));
    }

    private int submitPredictionStatus(String token, int innings, int over, String bucket) throws Exception {
        return mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":%d,"over":%d,"bucket":"%s"}
                                """.formatted(innings, over, bucket)))
                .andReturn()
                .getResponse()
                .getStatus();
    }
}
