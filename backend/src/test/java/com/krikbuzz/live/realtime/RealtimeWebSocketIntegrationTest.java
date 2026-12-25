package com.krikbuzz.live.realtime;

import static org.assertj.core.api.Assertions.assertThat;

import com.krikbuzz.live.TestcontainersConfiguration;
import com.krikbuzz.live.match.MatchDtos.BallDto;
import com.krikbuzz.live.match.MatchService;
import com.krikbuzz.live.scoring.DeliveryCommand;
import java.net.URI;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.ObjectMapper;

@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RealtimeWebSocketIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private MatchService matchService;

    @Autowired
    private OutboxRelay outboxRelay;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void replaysMissedBallsAndDeliversLiveBallsInOrder() throws Exception {
        matchService.ensureDemoMatchInitialized();
        BallDto b1 = matchService.advanceMatch("demo", DeliveryCommand.runs(1), false).orElseThrow();
        BallDto b2 = matchService.advanceMatch("demo", DeliveryCommand.runs(4), false).orElseThrow();
        outboxRelay.pollAndPublish();

        List<Long> receivedSeqs = new CopyOnWriteArrayList<>();
        CountDownLatch latch = new CountDownLatch(3);

        StandardWebSocketClient client = new StandardWebSocketClient();
        long since = b1.seq() - 1;
        URI uri = URI.create("ws://localhost:" + port + "/ws?matchId=demo&since=" + since);

        WebSocketSession session = client.execute(new TextWebSocketHandler() {
            @Override
            protected void handleTextMessage(WebSocketSession s, TextMessage message) {
                BallDto dto = objectMapper.readValue(message.getPayload(), BallDto.class);
                receivedSeqs.add(dto.seq());
                latch.countDown();
            }
        }, null, uri).get(5, TimeUnit.SECONDS);

        // Produce a live ball after connecting
        BallDto b3 = matchService.advanceMatch("demo", DeliveryCommand.runs(6), false).orElseThrow();
        outboxRelay.pollAndPublish();

        assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(receivedSeqs).containsExactly(b1.seq(), b2.seq(), b3.seq());
        session.close();
    }
}
