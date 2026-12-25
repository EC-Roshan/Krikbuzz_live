package com.krikbuzz.live.chat;

import com.krikbuzz.live.ai.ModerationResult;
import com.krikbuzz.live.chat.ChatDtos.ChatHistoryResponse;
import com.krikbuzz.live.chat.ChatDtos.ChatMessageDto;
import com.krikbuzz.live.chat.ChatDtos.ChatRequest;
import com.krikbuzz.live.exception.NotFoundException;
import com.krikbuzz.live.exception.ValidationException;
import com.krikbuzz.live.match.MatchRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ChatService {

    private final MatchRepository matchRepository;
    private final ChatRateLimiter rateLimiter;
    private final ModerationService moderationService;
    private final ChatPersistenceService persistenceService;
    private final ChatMessageRepository chatMessageRepository;

    public ChatService(
            MatchRepository matchRepository,
            ChatRateLimiter rateLimiter,
            ModerationService moderationService,
            ChatPersistenceService persistenceService,
            ChatMessageRepository chatMessageRepository
    ) {
        this.matchRepository = matchRepository;
        this.rateLimiter = rateLimiter;
        this.moderationService = moderationService;
        this.persistenceService = persistenceService;
        this.chatMessageRepository = chatMessageRepository;
    }

    public ChatMessageDto postMessage(String matchId, UUID userId, ChatRequest request) {
        if (!matchRepository.existsById(matchId)) {
            throw new NotFoundException("MATCH_NOT_FOUND", "Match not found: " + matchId);
        }

        String trimmed = request.text() == null ? "" : request.text().trim();
        if (trimmed.isEmpty() || trimmed.length() > 500) {
            throw new ValidationException("INVALID_CHAT_TEXT", "Chat message must be between 1 and 500 characters");
        }
        if (containsControlCharacters(trimmed)) {
            throw new ValidationException("INVALID_CHAT_TEXT", "Chat message contains unsupported control characters");
        }

        // 1. Atomic distributed rate limit check (5 attempts / 10s per user/match)
        rateLimiter.checkAndConsume(matchId, userId);

        // 2. AI moderation outside any DB transaction
        ModerationResult moderation = moderationService.moderateAndEnforce(trimmed);

        // 3. Short DB transaction to persist approved message + CHAT outbox event
        return persistenceService.saveApprovedMessageAndOutbox(matchId, userId, trimmed, moderation.model());
    }

    @Transactional(readOnly = true)
    public ChatHistoryResponse getHistory(String matchId, String beforeCursor, int limit) {
        if (!matchRepository.existsById(matchId)) {
            throw new NotFoundException("MATCH_NOT_FOUND", "Match not found: " + matchId);
        }
        int safeLimit = Math.min(100, Math.max(1, limit));
        PageRequest page = PageRequest.of(0, safeLimit);

        List<ChatMessageDto> messages;
        if (beforeCursor == null || beforeCursor.isBlank()) {
            messages = chatMessageRepository.findRecentApproved(matchId, page);
        } else {
            String[] parts = beforeCursor.trim().split("\\|", 2);
            if (parts.length != 2) {
                throw new ValidationException("INVALID_CURSOR", "Malformed chat pagination cursor");
            }
            Instant beforeCreatedAt;
            UUID beforeId;
            try {
                beforeCreatedAt = Instant.parse(parts[0]);
                beforeId = UUID.fromString(parts[1]);
            } catch (Exception ex) {
                throw new ValidationException("INVALID_CURSOR", "Malformed chat pagination cursor");
            }
            messages = chatMessageRepository.findApprovedBefore(matchId, beforeCreatedAt, beforeId, page);
        }

        String nextCursor = null;
        if (messages.size() == safeLimit) {
            ChatMessageDto last = messages.get(messages.size() - 1);
            nextCursor = last.createdAt().toString() + "|" + last.id();
        }
        return new ChatHistoryResponse(messages, nextCursor);
    }

    private static boolean containsControlCharacters(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t') {
                return true;
            }
        }
        return false;
    }
}
