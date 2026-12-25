package com.krikbuzz.live.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ChatDtos {

    private ChatDtos() {
    }

    public record ChatRequest(
            @NotBlank(message = "text is required")
            @Size(max = 500, message = "text must not exceed 500 characters")
            String text
    ) {
    }

    public record ChatMessageDto(
            UUID id,
            String name,
            String text,
            Instant createdAt
    ) {
    }

    public record ChatHistoryResponse(
            List<ChatMessageDto> messages,
            String nextCursor
    ) {
    }

    public record ChatEventDto(
            String type,
            UUID eventId,
            String matchId,
            ChatMessageDto message
    ) {
        public static ChatEventDto of(UUID eventId, String matchId, ChatMessageDto message) {
            return new ChatEventDto("chat", eventId, matchId, message);
        }
    }
}
