package com.krikbuzz.live.leaderboard;

import com.krikbuzz.live.leaderboard.LeaderboardDtos.LeaderboardResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping("/{id}/leaderboard")
    public ResponseEntity<LeaderboardResponse> getLeaderboard(@PathVariable("id") String matchId) {
        return ResponseEntity.ok(leaderboardService.getLeaderboard(matchId));
    }
}
