package com.krikbuzz.live.ai;

import com.krikbuzz.live.ai.AiDtos.InningsSummaryAiResult;
import com.krikbuzz.live.ai.AiDtos.InningsSummaryEventDto;
import com.krikbuzz.live.ai.AiDtos.InningsSummaryFacts;
import com.krikbuzz.live.realtime.OutboxEvent;
import com.krikbuzz.live.realtime.OutboxEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Component
public class InningsSummaryWorker {

    private static final Logger log = LoggerFactory.getLogger(InningsSummaryWorker.class);

    private final AiJobClaimService claimService;
    private final StatsService statsService;
    private final AiProvider aiProvider;
    private final InningsSummaryRepository summaryRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final AiProperties properties;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public InningsSummaryWorker(
            AiJobClaimService claimService,
            StatsService statsService,
            AiProvider aiProvider,
            InningsSummaryRepository summaryRepository,
            OutboxEventRepository outboxEventRepository,
            AiProperties properties,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.claimService = claimService;
        this.statsService = statsService;
        this.aiProvider = aiProvider;
        this.summaryRepository = summaryRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.ai.worker-poll-interval-ms:1000}")
    public void scheduledPoll() {
        if (!properties.workersEnabled()) {
            return;
        }
        processPendingJobs();
    }

    public int processPendingJobs() {
        List<AiJob> claimed = claimService.claimDueJobs("INNINGS_SUMMARY", 2);
        int completed = 0;

        for (AiJob job : claimed) {
            if (summaryRepository.existsById(job.getReferenceId())) {
                claimService.markCompleted(job.getId(), job.getClaimToken());
                completed++;
                continue;
            }

            InningsSummaryFacts facts;
            try {
                facts = statsService.loadInningsSummaryFacts(job.getReferenceId());
            } catch (Exception ex) {
                log.warn("Failed to load innings summary facts for job {}", job.getId(), ex);
                claimService.markRetryOrDeadLetter(job.getId(), job.getClaimToken(), "SUMMARY_LOAD_ERROR");
                continue;
            }

            try {
                InningsSummaryAiResult aiResult = aiProvider.generateInningsSummary(facts);
                saveSummaryAndOutbox(facts, aiResult.highlights(), "AI", aiResult.model());
                claimService.markCompleted(job.getId(), job.getClaimToken());
                completed++;
            } catch (Exception ex) {
                log.warn("AI innings summary failed for innings {}; saving deterministic fallback",
                        facts.inningsId(), ex);
                saveSummaryAndOutbox(facts, buildFallbackHighlights(facts), "FALLBACK", "fallback-v1");
                claimService.markCompleted(job.getId(), job.getClaimToken());
                completed++;
            }
        }
        return completed;
    }

    @Transactional
    protected void saveSummaryAndOutbox(
            InningsSummaryFacts facts,
            List<String> highlights,
            String source,
            String model
    ) {
        if (summaryRepository.existsById(facts.inningsId())) {
            return;
        }
        Instant now = clock.instant();
        summaryRepository.save(new InningsSummary(
                facts.inningsId(),
                facts.matchId(),
                facts.cycleId(),
                highlights,
                source,
                model,
                now
        ));

        UUID eventId = UUID.randomUUID();
        InningsSummaryEventDto eventDto = InningsSummaryEventDto.of(
                eventId, facts.matchId(), facts.cycleId(), facts.inningsId(), facts.inningsNo(), highlights, source
        );
        Map<String, Object> payload = objectMapper.convertValue(eventDto, new TypeReference<>() {});
        outboxEventRepository.save(new OutboxEvent(
                UUID.randomUUID(),
                facts.matchId(),
                null,
                "INNINGS_SUMMARY",
                eventId,
                payload,
                now
        ));
    }

    public static List<String> buildFallbackHighlights(InningsSummaryFacts facts) {
        String h1 = String.format("%s finished innings %d on %d/%d in %s overs.",
                facts.battingTeamName(), facts.inningsNo(), facts.runs(), facts.wickets(), facts.oversDisplay());
        String h2 = facts.topScorerName() != null
                ? String.format("Top scorer: %s with %d runs.", facts.topScorerName(), facts.topScorerRuns())
                : String.format("Total boundaries hit: %d fours and %d sixes.", facts.fours(), facts.sixes());
        String h3 = facts.bestBowlerName() != null
                ? String.format("Best bowling: %s (%d/%d).", facts.bestBowlerName(), facts.bestBowlerWickets(), facts.bestBowlerRuns())
                : String.format("Boundaries summary: %d fours and %d sixes.", facts.fours(), facts.sixes());
        return List.of(h1, h2, h3);
    }
}
