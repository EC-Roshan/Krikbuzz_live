package com.krikbuzz.live.chat;

import com.krikbuzz.live.auth.AuthPrincipal;
import com.krikbuzz.live.chat.ChatDtos.ChatHistoryResponse;
import com.krikbuzz.live.chat.ChatDtos.ChatMessageDto;
import com.krikbuzz.live.chat.ChatDtos.ChatRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/{id}/chat")
    public ResponseEntity<ChatMessageDto> postMessage(
            @PathVariable("id") String matchId,
            @AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody ChatRequest request
    ) {
        ChatMessageDto saved = chatService.postMessage(matchId, principal.userId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/{id}/chat")
    public ResponseEntity<ChatHistoryResponse> getHistory(
            @PathVariable("id") String matchId,
            @RequestParam(name = "before", required = false) String before,
            @RequestParam(name = "limit", defaultValue = "50") int limit
    ) {
        return ResponseEntity.ok(chatService.getHistory(matchId, before, limit));
    }
}
