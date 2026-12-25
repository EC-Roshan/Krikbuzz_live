package com.krikbuzz.live.match;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class MatchDtos {

    private MatchDtos() {
    }

    public record BallDto(
            String type,
            String matchId,
            long seq,
            UUID cycleId,
            int innings,
            int over,
            int deliveryNo,
            boolean legal,
            int batRuns,
            int extras,
            String extraType,
            boolean wicket,
            String dismissalType,
            UUID batterId,
            UUID bowlerId,
            ScoreAfterSnapshot score,
            Instant committedAt
    ) {
        public static BallDto from(Ball ball, int inningsNo, int overNumber) {
            return new BallDto(
                    "ball",
                    ball.getMatchId(),
                    ball.getSeq(),
                    ball.getCycleId(),
                    inningsNo,
                    overNumber,
                    ball.getDeliveryNo(),
                    ball.isLegal(),
                    ball.getBatRuns(),
                    ball.getExtras(),
                    ball.getExtraType(),
                    ball.isWicket(),
                    ball.getDismissalType(),
                    ball.getBatterId(),
                    ball.getBowlerId(),
                    ball.getScoreAfter(),
                    ball.getCommittedAt()
            );
        }
    }

    public record TeamDto(
            UUID id,
            String name,
            String shortName,
            String color
    ) {
        public static TeamDto from(Team team) {
            return new TeamDto(team.getId(), team.getName(), team.getShortName(), team.getColor());
        }
    }

    public record NextPredictionDto(
            int innings,
            int over,
            String status
    ) {
    }

    public record MatchSummaryDto(
            String id,
            String title,
            String status,
            UUID cycleId,
            long cycleNumber,
            int innings,
            TeamDto homeTeam,
            TeamDto awayTeam,
            TeamDto battingTeam,
            TeamDto bowlingTeam,
            ScoreAfterSnapshot score,
            long lastSeq,
            NextPredictionDto nextPrediction
    ) {
    }

    public record MatchesResponse(List<MatchSummaryDto> matches) {
    }

    public record BallsResponse(List<BallDto> balls) {
    }

    public record SimulateResponse(BallDto ball) {
    }

    public record BatterStatDto(
            UUID playerId,
            String name,
            int battingOrder,
            int runs,
            int balls,
            int fours,
            int sixes,
            double strikeRate,
            String dismissal,
            boolean onStrike,
            boolean nonStrike
    ) {
    }

    public record BowlerStatDto(
            UUID playerId,
            String name,
            String overs,
            int runs,
            int wickets,
            double economy,
            boolean currentBowler
    ) {
    }

    public record InningsScorecardDto(
            int inningsNo,
            String status,
            TeamDto battingTeam,
            TeamDto bowlingTeam,
            ScoreAfterSnapshot score,
            UUID strikerId,
            UUID nonStrikerId,
            UUID bowlerId,
            boolean freeHit,
            List<BatterStatDto> batters,
            List<BowlerStatDto> bowlers
    ) {
    }

    public record ScorecardResponse(
            String matchId,
            UUID cycleId,
            long cycleNumber,
            long lastSeq,
            List<InningsScorecardDto> innings
    ) {
    }
}
