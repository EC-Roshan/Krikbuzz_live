package com.krikbuzz.live.ai;

import com.krikbuzz.live.ai.AiDtos.BallFacts;
import com.krikbuzz.live.ai.AiDtos.CommentaryAiResult;
import com.krikbuzz.live.ai.AiDtos.CommentaryDto;
import com.krikbuzz.live.ai.AiDtos.CommentaryEventDto;
import com.krikbuzz.live.match.Ball;
import com.krikbuzz.live.match.BallRepository;
import com.krikbuzz.live.match.Innings;
import com.krikbuzz.live.match.InningsRepository;
import com.krikbuzz.live.match.Over;
import com.krikbuzz.live.match.OverRepository;
import com.krikbuzz.live.match.Player;
import com.krikbuzz.live.match.PlayerRepository;
import com.krikbuzz.live.realtime.OutboxEvent;
import com.krikbuzz.live.realtime.OutboxEventRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class CommentaryService {

    private static final String PROMPT_VERSION = "v1";

    private final BallRepository ballRepository;
    private final InningsRepository inningsRepository;
    private final OverRepository overRepository;
    private final PlayerRepository playerRepository;
    private final CommentaryRepository commentaryRepository;
    private final AiCacheRepository aiCacheRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public CommentaryService(
            BallRepository ballRepository,
            InningsRepository inningsRepository,
            OverRepository overRepository,
            PlayerRepository playerRepository,
            CommentaryRepository commentaryRepository,
            AiCacheRepository aiCacheRepository,
            OutboxEventRepository outboxEventRepository,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.ballRepository = ballRepository;
        this.inningsRepository = inningsRepository;
        this.overRepository = overRepository;
        this.playerRepository = playerRepository;
        this.commentaryRepository = commentaryRepository;
        this.aiCacheRepository = aiCacheRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    public record LoadedBallContext(BallFacts facts, List<String> squadNames, String inputHash) {
    }

    @Transactional(readOnly = true)
    public LoadedBallContext loadBallFacts(UUID ballId, String model) {
        Ball ball = ballRepository.findById(ballId)
                .orElseThrow(() -> new IllegalStateException("Ball not found: " + ballId));
        Innings innings = inningsRepository.findById(ball.getInningsId())
                .orElseThrow(() -> new IllegalStateException("Innings not found: " + ball.getInningsId()));
        Over over = overRepository.findById(ball.getOverId())
                .orElseThrow(() -> new IllegalStateException("Over not found: " + ball.getOverId()));

        List<Player> batPlayers = playerRepository.findByTeamIdOrderByBattingOrderAsc(innings.getBattingTeamId());
        List<Player> bowlPlayers = playerRepository.findByTeamIdOrderByBattingOrderAsc(innings.getBowlingTeamId());

        String batterName = batPlayers.stream()
                .filter(p -> p.getId().equals(ball.getBatterId()))
                .map(Player::getName)
                .findFirst().orElse("Batter");
        String bowlerName = bowlPlayers.stream()
                .filter(p -> p.getId().equals(ball.getBowlerId()))
                .map(Player::getName)
                .findFirst().orElse("Bowler");

        List<String> squadNames = new ArrayList<>();
        batPlayers.forEach(p -> squadNames.add(p.getName()));
        bowlPlayers.forEach(p -> squadNames.add(p.getName()));

        BallFacts facts = new BallFacts(
                ball.getId(),
                ball.getMatchId(),
                ball.getCycleId(),
                ball.getSeq(),
                innings.getInningsNo(),
                over.getOverNumber(),
                ball.getDeliveryNo(),
                batterName,
                bowlerName,
                ball.isLegal(),
                ball.getBatRuns(),
                ball.getExtras(),
                ball.getExtraType(),
                ball.isWicket(),
                ball.getDismissalType(),
                ball.getScoreAfter().runs(),
                ball.getScoreAfter().wickets(),
                ball.getScoreAfter().overs()
        );

        String canonical = String.join("|",
                PROMPT_VERSION,
                model,
                String.valueOf(facts.overNumber()),
                String.valueOf(facts.deliveryNo()),
                facts.batterName(),
                facts.bowlerName(),
                String.valueOf(facts.batRuns()),
                String.valueOf(facts.extras()),
                facts.extraType(),
                String.valueOf(facts.wicket()),
                String.valueOf(facts.dismissalType()),
                String.valueOf(facts.totalRuns()),
                String.valueOf(facts.totalWickets()),
                facts.oversDisplay()
        );
        return new LoadedBallContext(facts, squadNames, sha256(canonical));
    }

    @Transactional(readOnly = true)
    public AiCache findCached(String inputHash) {
        return aiCacheRepository.findById(inputHash).orElse(null);
    }

    @Transactional
    public void saveCommentaryAndOutbox(
            BallFacts facts,
            CommentaryAiResult result,
            String source,
            String inputHash,
            boolean writeCache
    ) {
        Instant now = clock.instant();
        String status = "FALLBACK".equals(source) ? "FALLBACK" : "COMPLETED";

        Commentary existing = commentaryRepository.findById(facts.ballId()).orElse(null);
        if (existing != null) {
            if ("COMPLETED".equals(existing.getStatus())) {
                return;
            }
            existing.setCommentaryText(result.text());
            existing.setSource(source);
            existing.setProvider(result.provider());
            existing.setModel(result.model());
            existing.setInputHash(inputHash);
            existing.setGeneratedAt(now);
            existing.setStatus(status);
            commentaryRepository.save(existing);
        } else {
            commentaryRepository.save(new Commentary(
                    facts.ballId(),
                    facts.matchId(),
                    facts.cycleId(),
                    facts.ballSeq(),
                    result.text(),
                    source,
                    result.provider(),
                    result.model(),
                    inputHash,
                    now,
                    status
            ));
        }

        if (writeCache && aiCacheRepository.findById(inputHash).isEmpty()) {
            aiCacheRepository.save(new AiCache(inputHash, result.model(), PROMPT_VERSION, result.text(), now));
        }

        UUID eventId = UUID.randomUUID();
        CommentaryEventDto eventDto = CommentaryEventDto.of(
                eventId,
                facts.matchId(),
                facts.cycleId(),
                facts.ballSeq(),
                result.text(),
                source
        );
        Map<String, Object> payload = objectMapper.convertValue(eventDto, new TypeReference<>() {});
        outboxEventRepository.save(new OutboxEvent(
                UUID.randomUUID(),
                facts.matchId(),
                null, // Commentary never allocates a ball seq
                "COMMENTARY",
                eventId,
                payload,
                now
        ));
    }

    @Transactional(readOnly = true)
    public List<CommentaryDto> getCommentarySince(String matchId, long since) {
        return commentaryRepository.findByMatchIdAndBallSeqGreaterThanOrderByBallSeqAsc(matchId, Math.max(0L, since))
                .stream()
                .map(c -> new CommentaryDto(
                        c.getBallId(), c.getBallSeq(), c.getCommentaryText(),
                        c.getSource(), c.getModel(), c.getGeneratedAt()))
                .toList();
    }

    public static String buildDeterministicFallback(BallFacts facts) {
        String outcome;
        if (facts.wicket()) {
            outcome = "WICKET (" + facts.dismissalType() + ")!";
        } else if ("WIDE".equals(facts.extraType())) {
            outcome = "Wide delivery, " + facts.extras() + " extra.";
        } else if ("NO_BALL".equals(facts.extraType())) {
            outcome = "No-ball, " + (facts.batRuns() + facts.extras()) + " runs added.";
        } else if (facts.batRuns() == 0) {
            outcome = "Dot ball.";
        } else {
            outcome = facts.batRuns() + (facts.batRuns() == 1 ? " run." : " runs.");
        }
        return String.format("%d.%d: %s to %s, %s Score %d/%d (%s).",
                facts.overNumber(), facts.deliveryNo(),
                facts.bowlerName(), facts.batterName(),
                outcome, facts.totalRuns(), facts.totalWickets(), facts.oversDisplay());
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
