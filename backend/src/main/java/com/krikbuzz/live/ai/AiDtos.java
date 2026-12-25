package com.krikbuzz.live.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class AiDtos {

    private AiDtos() {
    }

    public record BallFacts(
            UUID ballId,
            String matchId,
            UUID cycleId,
            long ballSeq,
            int inningsNo,
            int overNumber,
            int deliveryNo,
            String batterName,
            String bowlerName,
            boolean legal,
            int batRuns,
            int extras,
            String extraType,
            boolean wicket,
            String dismissalType,
            int totalRuns,
            int totalWickets,
            String oversDisplay
    ) {
    }

    public record CommentaryAiResult(
            String text,
            String provider,
            String model
    ) {
    }

    public record CommentaryDto(
            UUID ballId,
            long ballSeq,
            String text,
            String source,
            String model,
            Instant generatedAt
    ) {
    }

    public record CommentaryEventDto(
            String type,
            UUID eventId,
            String matchId,
            UUID cycleId,
            long ballSeq,
            String text,
            String source
    ) {
        public static CommentaryEventDto of(
                UUID eventId, String matchId, UUID cycleId, long ballSeq, String text, String source) {
            return new CommentaryEventDto("commentary", eventId, matchId, cycleId, ballSeq, text, source);
        }
    }

    public record IntentClassificationResult(
            MatchQuestionIntent intent,
            Integer inningsNo,
            String playerName
    ) {
    }

    public record AskRequest(
            @NotBlank(message = "question is required")
            @Size(max = 300, message = "question must not exceed 300 characters")
            String question
    ) {
    }

    public record AskResponse(String answer) {
    }

    public record InningsSummaryFacts(
            UUID inningsId,
            String matchId,
            UUID cycleId,
            int inningsNo,
            String battingTeamName,
            String bowlingTeamName,
            int runs,
            int wickets,
            String oversDisplay,
            Integer target,
            int fours,
            int sixes,
            String topScorerName,
            int topScorerRuns,
            String bestBowlerName,
            int bestBowlerWickets,
            int bestBowlerRuns,
            String resultSummary
    ) {
    }

    public record InningsSummaryAiResult(
            List<String> highlights,
            String model
    ) {
    }

    public record InningsSummaryEventDto(
            String type,
            UUID eventId,
            String matchId,
            UUID cycleId,
            UUID inningsId,
            int inningsNo,
            List<String> highlights,
            String source
    ) {
        public static InningsSummaryEventDto of(
                UUID eventId, String matchId, UUID cycleId, UUID inningsId, int inningsNo,
                List<String> highlights, String source) {
            return new InningsSummaryEventDto(
                    "innings_summary", eventId, matchId, cycleId, inningsId, inningsNo, highlights, source);
        }
    }
}
