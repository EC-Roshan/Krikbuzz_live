package com.krikbuzz.live.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.live.config.RealtimeProperties;
import com.krikbuzz.live.match.MatchDtos.BallDto;
import com.krikbuzz.live.match.ScoreAfterSnapshot;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

class OutboxRelayUnitTest {

    @Test
    void pollAndPublishMarksPublishedOnSuccessAndRetriesOnFailure() {
        OutboxClaimService claimService = mock(OutboxClaimService.class);
        MatchEventDispatcher dispatcher = mock(MatchEventDispatcher.class);
        EventBus eventBus = mock(EventBus.class);
        ObjectMapper objectMapper = new ObjectMapper();
        RealtimeProperties props = new RealtimeProperties(true, 150, 2000, 50, 32, 25000, true, "krikbuzz:match:");

        OutboxRelay relay = new OutboxRelay(claimService, dispatcher, eventBus, props, objectMapper);

        BallDto dto = new BallDto(
                "ball", "demo", 1L, UUID.randomUUID(), 1, 1, 1, true, 4, 0, "NONE",
                false, null, UUID.randomUUID(), UUID.randomUUID(),
                new ScoreAfterSnapshot(4, 0, 1, "0.1", 24.0, null, null),
                Instant.now()
        );
        Map<String, Object> payload = objectMapper.convertValue(dto, new TypeReference<>() {});

        UUID okId = UUID.randomUUID();
        OutboxEvent okEvent = new OutboxEvent(okId, "demo", 1L, "BALL", UUID.randomUUID(), payload, Instant.now());

        UUID failId = UUID.randomUUID();
        OutboxEvent failEvent = new OutboxEvent(failId, "demo", 2L, "BALL", UUID.randomUUID(), payload, Instant.now());
        failEvent.setAttempts(1);

        when(claimService.claimDueBatch(50)).thenReturn(List.of(okEvent, failEvent));
        doThrow(new RuntimeException("Redis down"))
                .doNothing()
                .when(eventBus).publish(eq("demo"), eq("BALL"), anyString());

        // First event throws in eventBus -> retry; second succeeds -> published
        int published = relay.pollAndPublish();

        assertThat(published).isEqualTo(1);
        verify(claimService).markRetry(okId, 0);
        verify(claimService, never()).markPublished(okId);
        verify(claimService).markPublished(failId);
    }
}
