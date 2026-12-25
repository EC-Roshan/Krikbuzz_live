package com.krikbuzz.live.chat;

import com.krikbuzz.live.chat.ChatDtos.ChatEventDto;
import com.krikbuzz.live.chat.ChatDtos.ChatMessageDto;
import com.krikbuzz.live.realtime.OutboxEvent;
import com.krikbuzz.live.realtime.OutboxEventRepository;
import com.krikbuzz.live.user.User;
import com.krikbuzz.live.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class ChatPersistenceService {

    private final ChatMessageRepository chatMessageRepository;
    private final UserRepository userRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public ChatPersistenceService(
            ChatMessageRepository chatMessageRepository,
            UserRepository userRepository,
            OutboxEventRepository outboxEventRepository,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.chatMessageRepository = chatMessageRepository;
        this.userRepository = userRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public ChatMessageDto saveApprovedMessageAndOutbox(
            String matchId,
            UUID userId,
            String text,
            String moderationModel
    ) {
        Instant now = clock.instant();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("Authenticated user not found: " + userId));

        ChatMessage saved = chatMessageRepository.save(new ChatMessage(
                UUID.randomUUID(),
                matchId,
                userId,
                text,
                now,
                "APPROVED",
                moderationModel
        ));

        ChatMessageDto dto = new ChatMessageDto(saved.getId(), user.getName(), saved.getText(), saved.getCreatedAt());
        UUID eventId = UUID.randomUUID();
        ChatEventDto eventDto = ChatEventDto.of(eventId, matchId, dto);
        Map<String, Object> payload = objectMapper.convertValue(eventDto, new TypeReference<>() {});

        outboxEventRepository.save(new OutboxEvent(
                UUID.randomUUID(),
                matchId,
                null, // Chat events never allocate a ball seq
                "CHAT",
                eventId,
                payload,
                now
        ));

        return dto;
    }
}
