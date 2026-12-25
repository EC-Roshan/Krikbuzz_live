package com.krikbuzz.live.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.krikbuzz.live.config.CorsProperties;
import com.krikbuzz.live.config.RealtimeProperties;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchDtos.BallDto;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.match.ScoreAfterSnapshot;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.web.socket.CloseStatus;
import tools.jackson.databind.ObjectMapper;

class RealtimeUnitTest {

    private RealtimeMetrics metrics;
    private MatchSessionRegistry registry;
    private SessionWriter sessionWriter;
    private BallHistoryReader historyReader;
    private MatchRepository matchRepository;
    private ReplayCoordinator replayCoordinator;
    private MatchEventDispatcher dispatcher;
    private ObjectMapper objectMapper;
    private RealtimeProperties props;

    @BeforeEach
    void setUp() {
        metrics = new RealtimeMetrics(null);
        registry = new MatchSessionRegistry(metrics);
        sessionWriter = new SessionWriter(registry, metrics);
        historyReader = mock(BallHistoryReader.class);
        matchRepository = mock(MatchRepository.class);
        objectMapper = new ObjectMapper();
        props = new RealtimeProperties(true, 150, 2000, 50, 32, 25000, false, "krikbuzz:match:");
        Clock clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);

        replayCoordinator = new ReplayCoordinator(
                matchRepository, historyReader, registry, sessionWriter, props, metrics, objectMapper
        );
        dispatcher = new MatchEventDispatcher(
                registry, sessionWriter, historyReader, props, metrics, objectMapper, clock
        );
    }

    private BallDto ball(long seq, int innings, UUID cycleId) {
        return new BallDto(
                "ball", "demo", seq, cycleId, innings, 1, (int) seq, true, 1, 0, "NONE",
                false, null, UUID.randomUUID(), UUID.randomUUID(),
                new ScoreAfterSnapshot((int) seq, 0, (int) seq, "0." + seq, 6.0, null, null),
                Instant.parse("2026-12-25T10:00:00Z")
        );
    }

    static final class RecordingTransport implements ClientSession.SessionTransport {
        final String id;
        final List<String> sent = Collections.synchronizedList(new ArrayList<>());
        volatile boolean open = true;
        volatile CloseStatus closedWith;
        CountDownLatch latch;

        RecordingTransport(String id, int expectedCount) {
            this.id = id;
            this.latch = new CountDownLatch(expectedCount);
        }

        @Override public String id() { return id; }
        @Override public boolean isOpen() { return open; }
        @Override public void sendText(String payload) {
            sent.add(payload);
            if (latch != null) latch.countDown();
        }
        @Override public void sendPing() {}
        @Override public void close(CloseStatus status) {
            this.open = false;
            this.closedWith = status;
        }
    }

    @Test
    void replayFollowedByLiveAndDuplicateSuppressionAndCycleTransition() throws Exception {
        UUID cycle1 = UUID.randomUUID();
        UUID cycle2 = UUID.randomUUID();
        Match match = mock(Match.class);
        when(match.getLastSeq()).thenReturn(2L);
        when(matchRepository.findById("demo")).thenReturn(Optional.of(match));
        when(historyReader.readRangeInBatches(eq("demo"), eq(0L), eq(2L), anyInt()))
                .thenReturn(List.of(ball(1, 1, cycle1), ball(2, 1, cycle1)));

        RecordingTransport transport = new RecordingTransport("s1", 4);
        ClientSession session = new ClientSession(transport, "demo", 0L, 32);

        replayCoordinator.startReplay(session, 0L);
        assertThat(session.getState()).isEqualTo(ClientSession.SessionState.LIVE);

        // Duplicate seq 2 should be suppressed
        dispatcher.dispatchBall(ball(2, 1, cycle1));
        assertThat(metrics.getDuplicateEvents()).isEqualTo(1);

        // Live seq 3 (innings 2) and seq 4 (new cycle2)
        dispatcher.dispatchBall(ball(3, 2, cycle1));
        dispatcher.dispatchBall(ball(4, 1, cycle2));

        assertThat(transport.latch.await(3, TimeUnit.SECONDS)).isTrue();
        assertThat(transport.sent).hasSize(4);
        List<Long> seqs = transport.sent.stream()
                .map(s -> objectMapper.readValue(s, BallDto.class).seq())
                .toList();
        assertThat(seqs).containsExactly(1L, 2L, 3L, 4L);

        registry.unregister(session);
        assertThat(registry.totalSessions()).isZero();
    }

    @Test
    void eventsArrivingDuringReplayAreMergedAndOutOfOrderGapIsRecovered() throws Exception {
        UUID cycle = UUID.randomUUID();
        RecordingTransport transport = new RecordingTransport("s2", 4);
        ClientSession session = new ClientSession(transport, "demo", 0L, 32);
        registry.register(session);

        // Simulate seq 1 already sent during replay, seq 2 arrived in replayBuffer
        session.setLastSentSeq(1L);
        session.bufferDuringReplay(ball(2, 1, cycle));
        assertThat(session.peekReplayBuffer().seq()).isEqualTo(2L);

        // Drain manually via transition & dispatch out-of-order seq 4 (gap seq 2, 3)
        session.transitionToLive();
        when(historyReader.readRangeInBatches(eq("demo"), eq(1L), eq(3L), anyInt()))
                .thenReturn(List.of(ball(2, 1, cycle), ball(3, 1, cycle)));

        dispatcher.dispatchBall(ball(4, 1, cycle));
        assertThat(metrics.getReplayGaps()).isEqualTo(1);
        assertThat(session.getLastSentSeq()).isEqualTo(4L);
    }

    @Test
    void slowClientExceedingQueueCapacityIsClosedAndUnregistered() throws Exception {
        RecordingTransport transport = new RecordingTransport("slow", 0);
        ClientSession slow = new ClientSession(transport, "demo", 0L, 1);
        registry.register(slow);

        // Fill queue without draining by calling enqueue directly once, then SessionWriter
        assertThat(slow.enqueueOutbound("{\"seq\":1}")).isTrue();
        boolean accepted = sessionWriter.enqueueAndSchedule(slow, "{\"seq\":2}");

        assertThat(accepted).isFalse();
        assertThat(metrics.getQueueOverflows()).isEqualTo(1);
        assertThat(transport.closedWith).isEqualTo(SessionWriter.SLOW_CONSUMER_CLOSE);
        assertThat(registry.findById("slow")).isNull();
        // Slow-replaying buffer overflow closes session cleanly
        RecordingTransport overflowTransport = new RecordingTransport("overflow", 0);
        ClientSession overflowSession = new ClientSession(overflowTransport, "demo", 0L, 1);
        registry.register(overflowSession);
        for (long i = 1; i <= 64; i++) {
            assertThat(overflowSession.bufferDuringReplay(ball(i, 1, UUID.randomUUID()))).isTrue();
        }
        assertThat(overflowSession.bufferDuringReplay(ball(65, 1, UUID.randomUUID()))).isFalse();

        // Non-ball event delivered to LIVE session does not alter lastSentSeq
        RecordingTransport liveTransport = new RecordingTransport("live-nb", 1);
        ClientSession liveSession = new ClientSession(liveTransport, "demo", 10L, 32);
        liveSession.transitionToLive();
        registry.register(liveSession);
        dispatcher.dispatchNonBallEvent("demo", "{\"type\":\"leaderboard\",\"entries\":[]}");
        assertThat(liveTransport.latch.await(2, TimeUnit.SECONDS)).isTrue();
        assertThat(liveSession.getLastSentSeq()).isEqualTo(10L);
        registry.unregister(liveSession);
    }

    @Test
    void handshakeInterceptorValidatesMatchCursorAndOrigin() {
        Match match = mock(Match.class);
        when(match.getId()).thenReturn("demo");
        when(match.getLastSeq()).thenReturn(10L);
        when(matchRepository.findById("demo")).thenReturn(Optional.of(match));
        when(matchRepository.findById("unknown")).thenReturn(Optional.empty());

        MatchHandshakeInterceptor interceptor = new MatchHandshakeInterceptor(
                matchRepository, new CorsProperties("http://localhost:5173")
        );

        ServerHttpResponse res = mock(ServerHttpResponse.class);
        // Valid without Origin (programmatic client)
        ServerHttpRequest validReq = mockRequest("ws://localhost:8080/ws?matchId=demo&since=5", null);
        var attrs = new HashMap<String, Object>();
        assertThat(interceptor.beforeHandshake(validReq, res, null, attrs)).isTrue();
        assertThat(attrs.get(MatchHandshakeInterceptor.ATTR_SINCE)).isEqualTo(5L);

        // Future cursor -> 400
        assertThat(interceptor.beforeHandshake(
                mockRequest("ws://localhost:8080/ws?matchId=demo&since=11", null), res, null, new HashMap<>()
        )).isFalse();

        // Unknown match -> 404
        assertThat(interceptor.beforeHandshake(
                mockRequest("ws://localhost:8080/ws?matchId=unknown&since=0", null), res, null, new HashMap<>()
        )).isFalse();

        // Disallowed Origin -> 403
        assertThat(interceptor.beforeHandshake(
                mockRequest("ws://localhost:8080/ws?matchId=demo&since=0", "https://evil.example"),
                res, null, new HashMap<>()
        )).isFalse();
    }

    private ServerHttpRequest mockRequest(String uri, String origin) {
        ServerHttpRequest req = mock(ServerHttpRequest.class);
        HttpHeaders headers = new HttpHeaders();
        if (origin != null) {
            headers.setOrigin(origin);
        }
        when(req.getURI()).thenReturn(URI.create(uri));
        when(req.getHeaders()).thenReturn(headers);
        return req;
    }
}
