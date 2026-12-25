package com.krikbuzz.live.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.krikbuzz.live.ai.AiProvider;
import com.krikbuzz.live.ai.ModerationResult;
import com.krikbuzz.live.ai.ModerationResult.Category;
import com.krikbuzz.live.ai.ModerationResult.Decision;
import com.krikbuzz.live.chat.ChatDtos.ChatMessageDto;
import com.krikbuzz.live.chat.ChatDtos.ChatRequest;
import com.krikbuzz.live.exception.ModerationBlockedException;
import com.krikbuzz.live.exception.NotFoundException;
import com.krikbuzz.live.exception.RateLimitExceededException;
import com.krikbuzz.live.exception.ServiceUnavailableException;
import com.krikbuzz.live.exception.ValidationException;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.realtime.OutboxEvent;
import com.krikbuzz.live.realtime.OutboxEventRepository;
import com.krikbuzz.live.user.Role;
import com.krikbuzz.live.user.User;
import com.krikbuzz.live.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;

class ChatServiceUnitTest {

    private MatchRepository matchRepository;
    private ChatRateLimiter rateLimiter;
    private AiProvider aiProvider;
    private ChatMessageRepository chatMessageRepository;
    private UserRepository userRepository;
    private OutboxEventRepository outboxEventRepository;
    private ChatService chatService;
    private Clock clock;

    @BeforeEach
    void setUp() {
        matchRepository = mock(MatchRepository.class);
        rateLimiter = mock(ChatRateLimiter.class);
        aiProvider = mock(AiProvider.class);
        chatMessageRepository = mock(ChatMessageRepository.class);
        userRepository = mock(UserRepository.class);
        outboxEventRepository = mock(OutboxEventRepository.class);
        clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);

        ModerationService moderationService = new ModerationService(aiProvider);
        ChatPersistenceService persistenceService = new ChatPersistenceService(
                chatMessageRepository, userRepository, outboxEventRepository, new ObjectMapper(), clock
        );
        chatService = new ChatService(
                matchRepository, rateLimiter, moderationService, persistenceService, chatMessageRepository
        );
    }

    @Test
    void approvesValidMessagePersistsAndCreatesChatOutboxWithNullSeq() {
        UUID userId = UUID.randomUUID();
        when(matchRepository.existsById("demo")).thenReturn(true);
        when(aiProvider.moderate(any())).thenReturn(
                new ModerationResult(Decision.APPROVE, Category.NONE, "ok", "gemini-2.5-flash")
        );
        when(userRepository.findById(userId)).thenReturn(Optional.of(
                new User(userId, "fan@example.test", "Demo Fan", "hash", Role.FAN, clock.instant())
        ));
        when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> inv.getArgument(0));

        ChatMessageDto result = chatService.postMessage("demo", userId, new ChatRequest("  Great batting!  "));

        assertThat(result.name()).isEqualTo("Demo Fan");
        assertThat(result.text()).isEqualTo("Great batting!");
        verify(rateLimiter).checkAndConsume("demo", userId);

        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo("CHAT");
        assertThat(outboxCaptor.getValue().getSeq()).isNull();
        assertThat(outboxCaptor.getValue().getMatchId()).isEqualTo("demo");
    }

    @Test
    void blocksAbuse422AndProviderOutage503WithoutPersistingOrBroadcasting() {
        UUID userId = UUID.randomUUID();
        when(matchRepository.existsById("demo")).thenReturn(true);

        when(aiProvider.moderate(any())).thenReturn(
                new ModerationResult(Decision.BLOCK, Category.ABUSE, "abusive", "gemini-2.5-flash")
        );
        assertThatThrownBy(() -> chatService.postMessage("demo", userId, new ChatRequest("bad message")))
                .isInstanceOf(ModerationBlockedException.class);
        verifyNoInteractions(chatMessageRepository, outboxEventRepository);

        when(aiProvider.moderate(any())).thenThrow(
                new ServiceUnavailableException("MODERATION_UNAVAILABLE", "timeout")
        );
        assertThatThrownBy(() -> chatService.postMessage("demo", userId, new ChatRequest("hello")))
                .isInstanceOf(ServiceUnavailableException.class);
        verifyNoInteractions(chatMessageRepository, outboxEventRepository);
    }

    @Test
    void rejectsBlankOversizedUnknownMatchAndRateLimit() {
        UUID userId = UUID.randomUUID();
        when(matchRepository.existsById("unknown")).thenReturn(false);
        assertThatThrownBy(() -> chatService.postMessage("unknown", userId, new ChatRequest("hi")))
                .isInstanceOf(NotFoundException.class);

        when(matchRepository.existsById("demo")).thenReturn(true);
        assertThatThrownBy(() -> chatService.postMessage("demo", userId, new ChatRequest("   ")))
                .isInstanceOf(ValidationException.class);
        assertThatThrownBy(() -> chatService.postMessage("demo", userId, new ChatRequest("a".repeat(501))))
                .isInstanceOf(ValidationException.class);

        doThrow(new RateLimitExceededException("Too many", 5)).when(rateLimiter).checkAndConsume("demo", userId);
        assertThatThrownBy(() -> chatService.postMessage("demo", userId, new ChatRequest("hi")))
                .isInstanceOf(RateLimitExceededException.class);
        verify(aiProvider, never()).moderate(any());
        verifyNoInteractions(chatMessageRepository, outboxEventRepository);
    }
}
