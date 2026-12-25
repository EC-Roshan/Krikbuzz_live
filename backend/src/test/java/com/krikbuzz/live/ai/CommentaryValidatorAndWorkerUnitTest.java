package com.krikbuzz.live.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.live.ai.AiDtos.BallFacts;
import com.krikbuzz.live.ai.AiDtos.CommentaryAiResult;
import com.krikbuzz.live.ai.CommentaryService.LoadedBallContext;
import com.krikbuzz.live.exception.ServiceUnavailableException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CommentaryValidatorAndWorkerUnitTest {

    private final CommentaryValidator validator = new CommentaryValidator();
    private final List<String> squad = List.of("Aarav Nair", "Rohan Deshmukh", "Zayn Qureshi", "Deepak Saini");

    private BallFacts sampleFacts() {
        return new BallFacts(
                UUID.randomUUID(), "demo", UUID.randomUUID(), 15L, 1, 3, 3,
                "Aarav Nair", "Deepak Saini", true, 4, 0, "NONE",
                false, null, 28, 1, "2.3"
        );
    }

    @Test
    void validatesGroundedCommentaryAndRejectsFabrications() {
        BallFacts facts = sampleFacts();

        assertThat(validator.isValid("3.3: Deepak Saini to Aarav Nair, 4 runs! Score 28/1.", facts, squad)).isTrue();
        // Fabricated speed / number
        assertThat(validator.isValid("Deepak Saini bowls at 145 mph for 4 runs.", facts, squad)).isFalse();
        // Wrong run count
        assertThat(validator.isValid("Aarav Nair hits 6 runs!", facts, squad)).isFalse();
        // Wrong player from squad
        assertThat(validator.isValid("Rohan Deshmukh scores 4 runs.", facts, squad)).isFalse();
        // Forbidden crowd/stadium claim
        assertThat(validator.isValid("The stadium crowd cheers as Aarav Nair hits 4.", facts, squad)).isFalse();
        // Multiline or >280 chars
        assertThat(validator.isValid("Line 1\nLine 2", facts, squad)).isFalse();
        assertThat(validator.isValid("a".repeat(281), facts, squad)).isFalse();
    }

    @Test
    void workerEmitsFallbackAndRetriesOnAiFailureAndCompletesOnSuccess() {
        AiJobClaimService claimService = mock(AiJobClaimService.class);
        CommentaryService commentaryService = mock(CommentaryService.class);
        AiProvider aiProvider = mock(AiProvider.class);
        AiProperties props = new AiProperties("gemini", "key", "gemini-2.5-flash", 2000, "", "", false, 1000, 5, 5);

        CommentaryWorker worker = new CommentaryWorker(claimService, commentaryService, validator, aiProvider, props);

        BallFacts facts = sampleFacts();
        LoadedBallContext ctx = new LoadedBallContext(facts, squad, "hash123");

        UUID j1 = UUID.randomUUID();
        UUID t1 = UUID.randomUUID();
        AiJob job1 = new AiJob(j1, "COMMENTARY", facts.ballId(), Instant.now());
        job1.setClaimToken(t1);

        when(claimService.claimDueJobs("COMMENTARY", 5)).thenReturn(List.of(job1));
        when(commentaryService.loadBallFacts(facts.ballId(), "gemini-2.5-flash")).thenReturn(ctx);
        when(commentaryService.findCached("hash123")).thenReturn(null);
        when(aiProvider.generateCommentary(facts)).thenThrow(new ServiceUnavailableException("COMMENTARY_UNAVAILABLE", "timeout"));

        int doneOnFail = worker.processPendingJobs();
        assertThat(doneOnFail).isZero();
        verify(commentaryService).saveCommentaryAndOutbox(eq(facts), any(), eq("FALLBACK"), eq("hash123"), eq(false));
        verify(claimService).markRetryOrDeadLetter(j1, t1, "AI_COMMENTARY_FAILED");

        // Now AI succeeds
        doReturn(new CommentaryAiResult("Aarav Nair scores 4 runs off Deepak Saini.", "gemini", "gemini-2.5-flash"))
                .when(aiProvider).generateCommentary(facts);
        int doneOnSuccess = worker.processPendingJobs();
        assertThat(doneOnSuccess).isEqualTo(1);
        verify(commentaryService).saveCommentaryAndOutbox(eq(facts), any(), eq("AI"), eq("hash123"), eq(true));
        verify(claimService).markCompleted(j1, t1);
    }

    @Test
    void claimServiceTransitionsToDeadLetterAtMaxAttempts() {
        AiJobRepository repo = mock(AiJobRepository.class);
        AiProperties props = new AiProperties("gemini", "key", "gemini-2.5-flash", 2000, "", "", false, 1000, 5, 3);
        Clock clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);
        AiJobClaimService claimService = new AiJobClaimService(repo, props, clock);

        UUID jobId = UUID.randomUUID();
        UUID token = UUID.randomUUID();
        AiJob job = new AiJob(jobId, "COMMENTARY", UUID.randomUUID(), clock.instant());
        job.setClaimToken(token);
        job.setAttempts(3);
        when(repo.findById(jobId)).thenReturn(Optional.of(job));

        claimService.markRetryOrDeadLetter(jobId, token, "AI_ERROR");
        assertThat(job.getStatus()).isEqualTo("DEAD_LETTER");
    }
}
