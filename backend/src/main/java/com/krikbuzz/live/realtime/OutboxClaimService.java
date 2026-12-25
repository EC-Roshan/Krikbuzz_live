package com.krikbuzz.live.realtime;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxClaimService {

    private static final Duration CLAIM_LEASE = Duration.ofSeconds(5);
    private static final int MAX_ATTEMPTS = 10;

    private final OutboxEventRepository repository;
    private final Clock clock;

    public OutboxClaimService(OutboxEventRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public List<OutboxEvent> claimDueBatch(int limit) {
        Instant now = clock.instant();
        List<OutboxEvent> events = repository.claimDueEvents(now, limit);
        Instant leaseUntil = now.plus(CLAIM_LEASE);
        for (OutboxEvent event : events) {
            event.setAttempts(event.getAttempts() + 1);
            event.setNextAttemptAt(leaseUntil);
        }
        return repository.saveAll(events);
    }

    @Transactional
    public void markPublished(UUID eventId) {
        repository.findById(eventId).ifPresent(event -> {
            event.setStatus("PUBLISHED");
            event.setPublishedAt(clock.instant());
            repository.save(event);
        });
    }

    @Transactional
    public void markRetry(UUID eventId, int currentAttempts) {
        repository.findById(eventId).ifPresent(event -> {
            if (currentAttempts >= MAX_ATTEMPTS) {
                event.setStatus("FAILED");
            } else {
                long backoffSeconds = Math.min(60L, 1L << Math.min(6, currentAttempts));
                event.setNextAttemptAt(clock.instant().plusSeconds(backoffSeconds));
            }
            repository.save(event);
        });
    }
}
