package com.krikbuzz.live.match;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.live.TestcontainersConfiguration;
import com.krikbuzz.live.ai.AiJobRepository;
import com.krikbuzz.live.match.MatchDtos.BallDto;
import com.krikbuzz.live.realtime.OutboxEventRepository;
import com.krikbuzz.live.scoring.DeliveryCommand;
import com.krikbuzz.live.scoring.DismissalType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
class MatchIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MatchService matchService;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private MatchCycleRepository cycleRepository;

    @Autowired
    private BallRepository ballRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private AiJobRepository aiJobRepository;

    @BeforeEach
    void setUp() {
        matchService.ensureDemoMatchInitialized();
    }

    @Test
    void endpointsExposeLiveMatchBallsScorecardAndEnforceAdminSimulate() throws Exception {
        // 1. GET /api/matches returns demo
        mockMvc.perform(get("/api/matches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matches[0].id").value("demo"))
                .andExpect(jsonPath("$.matches[0].status").value("LIVE"))
                .andExpect(jsonPath("$.matches[0].nextPrediction.over").isNumber());

        // 2. Unauthenticated simulate -> 401
        mockMvc.perform(post("/api/matches/demo/simulate"))
                .andExpect(status().isUnauthorized());

        // 3. FAN simulate -> 403
        MvcResult fanSignup = mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"matchfan@example.test","password":"StrongPassword123","name":"Match Fan"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String fanToken = objectMapper.readTree(fanSignup.getResponse().getContentAsString())
                .get("token").asString();

        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + fanToken))
                .andExpect(status().isForbidden());

        // 4. ADMIN login & simulate
        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"admin@test.local","password":"TestAdminPassword123!"}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
                .get("token").asString();

        long seqBefore = matchRepository.findById("demo").orElseThrow().getLastSeq();

        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ball.type").value("ball"))
                .andExpect(jsonPath("$.ball.matchId").value("demo"))
                .andExpect(jsonPath("$.ball.seq").value(seqBefore + 1));

        // 5. Unknown match -> 404; negative/ahead/malformed since -> 400
        mockMvc.perform(post("/api/matches/unknown/simulate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/matches/demo/balls?since=-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_CURSOR"));

        mockMvc.perform(get("/api/matches/demo/balls?since=999999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("CURSOR_AHEAD"));

        mockMvc.perform(get("/api/matches/demo/balls?since=abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_PARAMETER"));

        // 6. Ordered balls since seqBefore
        mockMvc.perform(get("/api/matches/demo/balls?since=" + seqBefore))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls[0].type").value("ball"))
                .andExpect(jsonPath("$.balls[0].seq").value(seqBefore + 1));

        // 7. Scorecard
        mockMvc.perform(get("/api/matches/demo/scorecard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.matchId").value("demo"))
                .andExpect(jsonPath("$.innings[0].inningsNo").value(1));
    }

    @Test
    void fullCycleTieAndLoopPreservesMonotonicSeq() {
        long startSeq = matchRepository.findById("demo").orElseThrow().getLastSeq();
        long startCycleNo = cycleRepository.findTopByMatchIdOrderByCycleNumberDesc("demo")
                .orElseThrow().getCycleNumber();

        // Innings 1: 4 runs, then 10 wickets -> total 4
        matchService.advanceMatch("demo", DeliveryCommand.runs(4), false);
        for (int i = 0; i < 10; i++) {
            matchService.advanceMatch("demo", DeliveryCommand.wicket(DismissalType.BOWLED), false);
        }

        // Innings 2: 4 runs, then 10 wickets -> tied at 4, initializes new cycle without resetting seq
        matchService.advanceMatch("demo", DeliveryCommand.runs(4), false);
        for (int i = 0; i < 10; i++) {
            matchService.advanceMatch("demo", DeliveryCommand.wicket(DismissalType.CAUGHT), false);
        }

        Match after = matchRepository.findById("demo").orElseThrow();
        assertThat(after.getLastSeq()).isEqualTo(startSeq + 22);

        MatchCycle newCycle = cycleRepository.findTopByMatchIdOrderByCycleNumberDesc("demo").orElseThrow();
        assertThat(newCycle.getCycleNumber()).isEqualTo(startCycleNo + 1);
        assertThat(newCycle.getStatus()).isEqualTo("LIVE");
    }

    @Test
    void concurrentSimulateProducesStrictlyUniqueIncreasingSeqAndRollbackLeavesStateClean() throws Exception {
        long seqBefore = matchRepository.findById("demo").orElseThrow().getLastSeq();
        long ballsBefore = ballRepository.count();
        long outboxBefore = outboxEventRepository.count();
        long jobsBefore = aiJobRepository.count();

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Callable<BallDto>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            tasks.add(() -> matchService.advanceMatch("demo", DeliveryCommand.runs(1), false).orElseThrow());
        }

        List<Future<BallDto>> futures = pool.invokeAll(tasks);
        pool.shutdown();

        Set<Long> seqs = new HashSet<>();
        for (Future<BallDto> f : futures) {
            seqs.add(f.get().seq());
        }
        assertThat(seqs).hasSize(threads);
        for (long i = 1; i <= threads; i++) {
            assertThat(seqs).contains(seqBefore + i);
        }

        assertThat(ballRepository.count()).isEqualTo(ballsBefore + threads);
        assertThat(outboxEventRepository.count()).isEqualTo(outboxBefore + threads);
        assertThat(aiJobRepository.count()).isEqualTo(jobsBefore + threads);

        // Trigger a rollback via wicket on free-hit
        matchService.advanceMatch("demo", DeliveryCommand.noBall(0), false);
        long seqBeforeError = matchRepository.findById("demo").orElseThrow().getLastSeq();
        long ballsBeforeError = ballRepository.count();

        assertThatThrownBy(() ->
                matchService.advanceMatch("demo", DeliveryCommand.wicket(DismissalType.BOWLED), false))
                .isInstanceOf(IllegalStateException.class);

        assertThat(matchRepository.findById("demo").orElseThrow().getLastSeq()).isEqualTo(seqBeforeError);
        assertThat(ballRepository.count()).isEqualTo(ballsBeforeError);
    }
}
