package com.krikbuzz.live.match;

import com.krikbuzz.live.match.MatchDtos.BallDto;
import com.krikbuzz.live.match.MatchDtos.BallsResponse;
import com.krikbuzz.live.match.MatchDtos.MatchesResponse;
import com.krikbuzz.live.match.MatchDtos.ScorecardResponse;
import com.krikbuzz.live.match.MatchDtos.SimulateResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchService matchService;

    public MatchController(MatchService matchService) {
        this.matchService = matchService;
    }

    @GetMapping
    public ResponseEntity<MatchesResponse> listMatches() {
        return ResponseEntity.ok(matchService.getMatches());
    }

    @GetMapping("/{id}/balls")
    public ResponseEntity<BallsResponse> getBalls(
            @PathVariable("id") String matchId,
            @RequestParam(name = "since", defaultValue = "0") long since
    ) {
        return ResponseEntity.ok(matchService.getBallsSince(matchId, since));
    }

    @GetMapping("/{id}/scorecard")
    public ResponseEntity<ScorecardResponse> getScorecard(@PathVariable("id") String matchId) {
        return ResponseEntity.ok(matchService.getScorecard(matchId));
    }

    @PostMapping("/{id}/simulate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SimulateResponse> simulateBall(@PathVariable("id") String matchId) {
        BallDto ball = matchService.advanceMatch(matchId, null, false)
                .orElseThrow(() -> new IllegalStateException("Simulation did not produce a ball"));
        return ResponseEntity.ok(new SimulateResponse(ball));
    }
}
