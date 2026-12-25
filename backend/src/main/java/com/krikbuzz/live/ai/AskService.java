package com.krikbuzz.live.ai;

import com.krikbuzz.live.ai.AiDtos.AskRequest;
import com.krikbuzz.live.ai.AiDtos.AskResponse;
import com.krikbuzz.live.ai.AiDtos.IntentClassificationResult;
import com.krikbuzz.live.ai.VerifiedMatchFacts.PlayerFact;
import com.krikbuzz.live.chat.ChatRateLimiter;
import com.krikbuzz.live.exception.NotFoundException;
import com.krikbuzz.live.exception.ValidationException;
import com.krikbuzz.live.match.MatchRepository;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class AskService {

    public static final String REFUSAL_ANSWER =
            "I cannot answer that from the verified match data currently stored.";

    private final MatchRepository matchRepository;
    private final ChatRateLimiter rateLimiter;
    private final AiProvider aiProvider;
    private final StatsService statsService;

    public AskService(
            MatchRepository matchRepository,
            ChatRateLimiter rateLimiter,
            AiProvider aiProvider,
            StatsService statsService
    ) {
        this.matchRepository = matchRepository;
        this.rateLimiter = rateLimiter;
        this.aiProvider = aiProvider;
        this.statsService = statsService;
    }

    public AskResponse ask(String matchId, UUID userId, AskRequest request) {
        if (!matchRepository.existsById(matchId)) {
            throw new NotFoundException("MATCH_NOT_FOUND", "Match not found: " + matchId);
        }
        String question = request.question() == null ? "" : request.question().trim();
        if (question.isEmpty() || question.length() > 300) {
            throw new ValidationException("INVALID_QUESTION", "Question must be between 1 and 300 characters");
        }

        rateLimiter.checkAndConsume("ask:" + matchId, userId);

        IntentClassificationResult classification;
        try {
            classification = aiProvider.classifyQuestionIntent(question);
        } catch (Exception ex) {
            classification = fallbackClassify(question);
        }

        if (classification.intent() == MatchQuestionIntent.UNSUPPORTED) {
            return new AskResponse(REFUSAL_ANSWER);
        }

        VerifiedMatchFacts facts = statsService.loadVerifiedFacts(matchId, classification.inningsNo());
        String answer = renderAnswer(classification, facts);
        return new AskResponse(answer);
    }

    String renderAnswer(IntentClassificationResult classification, VerifiedMatchFacts facts) {
        return switch (classification.intent()) {
            case TOP_SCORER -> {
                if (facts.topScorers().isEmpty()) {
                    yield "No runs have been scored yet in innings " + facts.inningsNo() + ".";
                }
                if (facts.topScorers().size() == 1) {
                    PlayerFact top = facts.topScorers().get(0);
                    yield String.format("The top scorer in innings %d is %s with %d runs (%d balls).",
                            facts.inningsNo(), top.name(), top.batRuns(), top.batBalls());
                }
                String names = facts.topScorers().stream()
                        .map(PlayerFact::name)
                        .collect(Collectors.joining(" and "));
                int runs = facts.topScorers().get(0).batRuns();
                yield String.format("The top scorers in innings %d are tied: %s with %d runs each.",
                        facts.inningsNo(), names, runs);
            }
            case TOP_WICKET_TAKER -> {
                if (facts.topWicketTakers().isEmpty()) {
                    yield "No wickets have fallen yet in innings " + facts.inningsNo() + ".";
                }
                if (facts.topWicketTakers().size() == 1) {
                    PlayerFact top = facts.topWicketTakers().get(0);
                    yield String.format("The highest wicket taker in innings %d is %s with %d wickets (%d runs conceded).",
                            facts.inningsNo(), top.name(), top.bowlWickets(), top.bowlRuns());
                }
                String names = facts.topWicketTakers().stream()
                        .map(PlayerFact::name)
                        .collect(Collectors.joining(" and "));
                int wkts = facts.topWicketTakers().get(0).bowlWickets();
                yield String.format("The highest wicket takers in innings %d are tied: %s with %d wickets each.",
                        facts.inningsNo(), names, wkts);
            }
            case CURRENT_SCORE -> String.format("%s are %d/%d after %s overs in innings %d (cycle %d).",
                    facts.battingTeamName(), facts.runs(), facts.wickets(),
                    facts.oversDisplay(), facts.inningsNo(), facts.cycleNumber());
            case CURRENT_RUN_RATE -> String.format("The current run rate in innings %d is %.2f runs per over.",
                    facts.inningsNo(), facts.runRate());
            case REQUIRED_RUN_RATE -> {
                if (facts.target() == null || facts.requiredRunRate() == null) {
                    yield "Required run rate is not applicable because this innings is not chasing a target.";
                }
                yield String.format("The required run rate to reach %d is %.2f runs per over.",
                        facts.target(), facts.requiredRunRate());
            }
            case TOTAL_WICKETS -> String.format("%d wickets have fallen in innings %d.",
                    facts.wickets(), facts.inningsNo());
            case BOUNDARIES -> String.format("Innings %d has %d fours and %d sixes so far.",
                    facts.inningsNo(), facts.totalFours(), facts.totalSixes());
            case EXTRAS -> String.format("There have been %d extra runs conceded in innings %d.",
                    facts.totalExtras(), facts.inningsNo());
            case TOTAL_OVERS -> String.format("%s overs (%d legal deliveries) have been bowled in innings %d.",
                    facts.oversDisplay(), facts.legalBalls(), facts.inningsNo());
            case REMAINING_BALLS -> String.format("There are %d legal deliveries remaining in innings %d.",
                    facts.remainingBalls(), facts.inningsNo());
            case TARGET -> facts.target() == null
                    ? "No target is set yet because innings 1 is still in progress."
                    : String.format("The target for %s is %d runs.", facts.battingTeamName(), facts.target());
            case MATCH_RESULT -> facts.completedCycleResult() == null
                    ? String.format("Cycle %d is currently %s; no final result is recorded yet.",
                            facts.cycleNumber(), facts.inningsStatus())
                    : facts.completedCycleResult();
            case BATTER_RUNS -> {
                PlayerFact p = findPlayer(facts, classification.playerName());
                yield p == null
                        ? REFUSAL_ANSWER
                        : String.format("%s has scored %d runs off %d balls (%d fours, %d sixes) in innings %d.",
                                p.name(), p.batRuns(), p.batBalls(), p.fours(), p.sixes(), facts.inningsNo());
            }
            case BOWLER_STATS -> {
                PlayerFact p = findPlayer(facts, classification.playerName());
                yield p == null
                        ? REFUSAL_ANSWER
                        : String.format("%s has bowled %s overs, conceded %d runs, and taken %d wickets (economy %.2f) in innings %d.",
                                p.name(), p.bowlOvers(), p.bowlRuns(), p.bowlWickets(), p.economy(), facts.inningsNo());
            }
            case UNSUPPORTED -> REFUSAL_ANSWER;
        };
    }

    private PlayerFact findPlayer(VerifiedMatchFacts facts, String playerName) {
        if (playerName == null || playerName.isBlank()) {
            return null;
        }
        String needle = playerName.trim().toLowerCase(Locale.ROOT);
        return facts.allPlayers().stream()
                .filter(p -> p.name().toLowerCase(Locale.ROOT).contains(needle))
                .findFirst()
                .orElse(null);
    }

    static IntentClassificationResult fallbackClassify(String question) {
        String q = question.toLowerCase(Locale.ROOT);
        if (q.contains("ignore") || q.contains("system prompt") || q.contains("api key")
                || q.contains("secret") || q.contains("who will win") || q.contains("predict the winner")
                || q.contains("world cup") || q.contains("ipl")) {
            return new IntentClassificationResult(MatchQuestionIntent.UNSUPPORTED, null, null);
        }
        if (q.contains("top scorer") || q.contains("most runs") || q.contains("highest scorer")) {
            return new IntentClassificationResult(MatchQuestionIntent.TOP_SCORER, null, null);
        }
        if (q.contains("wicket taker") || q.contains("most wickets")) {
            return new IntentClassificationResult(MatchQuestionIntent.TOP_WICKET_TAKER, null, null);
        }
        if (q.contains("required run rate") || q.contains("rrr")) {
            return new IntentClassificationResult(MatchQuestionIntent.REQUIRED_RUN_RATE, null, null);
        }
        if (q.contains("run rate") || q.contains("crr")) {
            return new IntentClassificationResult(MatchQuestionIntent.CURRENT_RUN_RATE, null, null);
        }
        if (q.contains("target")) {
            return new IntentClassificationResult(MatchQuestionIntent.TARGET, null, null);
        }
        if (q.contains("remaining balls") || q.contains("balls left")) {
            return new IntentClassificationResult(MatchQuestionIntent.REMAINING_BALLS, null, null);
        }
        if (q.contains("extras")) {
            return new IntentClassificationResult(MatchQuestionIntent.EXTRAS, null, null);
        }
        if (q.contains("fours") || q.contains("sixes") || q.contains("boundaries")) {
            return new IntentClassificationResult(MatchQuestionIntent.BOUNDARIES, null, null);
        }
        if (q.contains("score")) {
            return new IntentClassificationResult(MatchQuestionIntent.CURRENT_SCORE, null, null);
        }
        if (q.contains("wickets")) {
            return new IntentClassificationResult(MatchQuestionIntent.TOTAL_WICKETS, null, null);
        }
        if (q.contains("overs")) {
            return new IntentClassificationResult(MatchQuestionIntent.TOTAL_OVERS, null, null);
        }
        return new IntentClassificationResult(MatchQuestionIntent.UNSUPPORTED, null, null);
    }
}
