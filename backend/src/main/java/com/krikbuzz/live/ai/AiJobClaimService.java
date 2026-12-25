package com.krikbuzz.live.ai;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AiJobClaimService {

    private static final Duration LEASE_DURATION = Duration.ofSeconds(30);

    private final AiJobRepository repository;
    private final AiProperties properties;
    private final Clock clock;

    public AiJobClaimService(AiJobRepository repository, AiProperties properties, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public List<AiJob> claimDueJobs(String type, int limit) {
        Instant now = clock.instant();
        List<AiJob> jobs = repository.claimDueJobs(type, now, Math.max(1, limit));
        Instant leaseUntil = now.plus(LEASE_DURATION);
        for (AiJob job : jobs) {
            job.setStatus("LEASED");
            job.setClaimToken(UUID.randomUUID());
            job.setLeaseUntil(leaseUntil);
            job.setAttempts(job.getAttempts() + 1);
        }
        return repository.saveAll(jobs);
    }

    @Transactional
    public boolean markCompleted(UUID jobId, UUID claimToken) {
        return repository.findById(jobId).map(job -> {
            if (!claimToken.equals(job.getClaimToken())) {
                return false;
            }
            job.setStatus("COMPLETED");
            job.setLeaseUntil(null);
            job.setLastErrorCode(null);
            repository.save(job);
            return true;
        }).orElse(false);
    }

    @Transactional
    public void markRetryOrDeadLetter(UUID jobId, UUID claimToken, String errorCode) {
        repository.findById(jobId).ifPresent(job -> {
            if (!claimToken.equals(job.getClaimToken())) {
                return;
            }
            int maxAttempts = Math.max(1, properties.maxJobAttempts());
            job.setLastErrorCode(errorCode);
            job.setLeaseUntil(null);
            if (job.getAttempts() >= maxAttempts) {
                job.setStatus("DEAD_LETTER");
            } else {
                long baseDelay = Math.min(120L, 1L << Math.min(6, job.getAttempts()));
                long jitter = ThreadLocalRandom.current().nextLong(0, 3);
                job.setStatus("READY");
                job.setNextAttemptAt(clock.instant().plusSeconds(baseDelay + jitter));
            }
            repository.save(job);
        });
    }
}
