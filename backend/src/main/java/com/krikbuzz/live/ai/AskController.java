package com.krikbuzz.live.ai;

import com.krikbuzz.live.ai.AiDtos.AskRequest;
import com.krikbuzz.live.ai.AiDtos.AskResponse;
import com.krikbuzz.live.ai.AiDtos.CommentaryDto;
import com.krikbuzz.live.auth.AuthPrincipal;
import jakarta.validation.Valid;
import java.util.List;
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
public class AskController {

    private final AskService askService;
    private final CommentaryService commentaryService;

    public AskController(AskService askService, CommentaryService commentaryService) {
        this.askService = askService;
        this.commentaryService = commentaryService;
    }

    @PostMapping("/{id}/ask")
    public ResponseEntity<AskResponse> ask(
            @PathVariable("id") String matchId,
            @AuthenticationPrincipal AuthPrincipal principal,
            @Valid @RequestBody AskRequest request
    ) {
        return ResponseEntity.ok(askService.ask(matchId, principal.userId(), request));
    }

    @GetMapping("/{id}/commentary")
    public ResponseEntity<List<CommentaryDto>> getCommentary(
            @PathVariable("id") String matchId,
            @RequestParam(name = "since", defaultValue = "0") long since
    ) {
        return ResponseEntity.ok(commentaryService.getCommentarySince(matchId, since));
    }
}
