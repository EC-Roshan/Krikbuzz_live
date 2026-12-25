package com.krikbuzz.live.leaderboard;

import java.util.List;
import java.util.UUID;

public final class LeaderboardDtos {

    private LeaderboardDtos() {
    }

    public record LeaderboardEntryDto(
            int rank,
            UUID userId,
            String name,
            long points
    ) {
    }

    public record LeaderboardResponse(
            UUID cycleId,
            List<LeaderboardEntryDto> entries
    ) {
    }

    public record LeaderboardEventDto(
            String type,
            UUID eventId,
            String matchId,
            UUID cycleId,
            List<LeaderboardEntryDto> entries
    ) {
        public static LeaderboardEventDto of(UUID eventId, String matchId, UUID cycleId, List<LeaderboardEntryDto> entries) {
            return new LeaderboardEventDto("leaderboard", eventId, matchId, cycleId, entries);
        }
    }
}
