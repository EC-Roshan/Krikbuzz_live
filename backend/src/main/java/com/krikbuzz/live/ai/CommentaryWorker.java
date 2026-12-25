package com.krikbuzz.live.ai;

import com.krikbuzz.live.ai.AiDtos.CommentaryAiResult;
import com.krikbuzz.live.ai.CommentaryService.LoadedBallContext;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class CommentaryWorker {

    private static final Logger log = LoggerFactory.getLogger(CommentaryWorker.class);

    private final AiJobClaimService claimService;
    private final CommentaryService commentaryService;
    private final CommentaryValidator validator;
    private final AiProvider aiProvider;
    private final AiProperties properties;

    public CommentaryWorker(
            AiJobClaimService claimService,
            CommentaryService commentaryService,
            CommentaryValidator validator,
            AiProvider aiProvider,
            AiProperties properties
    ) {
        this.claimService = claimService;
        this.commentaryService = commentaryService;
        this.validator = validator;
        this.aiProvider = aiProvider;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${app.ai.worker-poll-interval-ms:1000}")
    public void scheduledPoll() {
        if (!properties.workersEnabled()) {
            return;
        }
        processPendingJobs();
    }

    public int processPendingJobs() {
        List<AiJob> claimed = claimService.claimDueJobs("COMMENTARY", properties.workerBatchSize());
        int completed = 0;

        for (AiJob job : claimed) {
            String model = properties.model() == null ? "default" : properties.model();
            LoadedBallContext ctx;
            try {
                ctx = commentaryService.loadBallFacts(job.getReferenceId(), model);
            } catch (Exception ex) {
                log.warn("Failed to load ball facts for AI job {}", job.getId(), ex);
                claimService.markRetryOrDeadLetter(job.getId(), job.getClaimToken(), "BALL_LOAD_ERROR");
                continue;
            }

            AiCache cached = commentaryService.findCached(ctx.inputHash());
            if (cached != null) {
                commentaryService.saveCommentaryAndOutbox(
                        ctx.facts(),
                        new CommentaryAiResult(cached.getText(), properties.provider(), cached.getModel()),
                        "CACHE",
                        ctx.inputHash(),
                        false
                );
                claimService.markCompleted(job.getId(), job.getClaimToken());
                completed++;
                continue;
            }

            try {
                CommentaryAiResult aiResult = aiProvider.generateCommentary(ctx.facts());
                if (!validator.isValid(aiResult.text(), ctx.facts(), ctx.squadNames())) {
                    throw new IllegalStateException("Commentary failed grounding validation");
                }
                commentaryService.saveCommentaryAndOutbox(ctx.facts(), aiResult, "AI", ctx.inputHash(), true);
                claimService.markCompleted(job.getId(), job.getClaimToken());
                completed++;
            } catch (Exception ex) {
                log.warn("AI commentary failed for ballSeq {}; emitting labeled FALLBACK and scheduling retry",
                        ctx.facts().ballSeq(), ex);
                String fallbackText = CommentaryService.buildDeterministicFallback(ctx.facts());
                commentaryService.saveCommentaryAndOutbox(
                        ctx.facts(),
                        new CommentaryAiResult(fallbackText, "deterministic", "fallback-v1"),
                        "FALLBACK",
                        ctx.inputHash(),
                        false
                );
                claimService.markRetryOrDeadLetter(job.getId(), job.getClaimToken(), "AI_COMMENTARY_FAILED");
            }
        }
        return completed;
    }
}
