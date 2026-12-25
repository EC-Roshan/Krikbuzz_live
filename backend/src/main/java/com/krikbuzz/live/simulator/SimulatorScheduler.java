package com.krikbuzz.live.simulator;

import com.krikbuzz.live.config.SimulatorProperties;
import com.krikbuzz.live.match.MatchService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(name = "app.simulator.enabled", havingValue = "true", matchIfMissing = true)
public class SimulatorScheduler {

    private static final Logger log = LoggerFactory.getLogger(SimulatorScheduler.class);
    private static final Duration LEASE_TTL = Duration.ofSeconds(10);

    private final String instanceId = "node-" + UUID.randomUUID();
    private final SimulatorLeaseRepository leaseRepository;
    private final MatchService matchService;
    private final SimulatorProperties properties;
    private final Clock clock;

    public SimulatorScheduler(
            SimulatorLeaseRepository leaseRepository,
            MatchService matchService,
            SimulatorProperties properties,
            Clock clock
    ) {
        this.leaseRepository = leaseRepository;
        this.matchService = matchService;
        this.properties = properties;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        try {
            matchService.ensureDemoMatchInitialized();
        } catch (Exception ex) {
            log.error("Failed to initialize demo match on startup", ex);
        }
    }

    @Scheduled(fixedDelayString = "${app.simulator.interval-ms:3000}", initialDelay = 1000)
    public void tick() {
        if (!properties.enabled()) {
            return;
        }
        try {
            if (!tryAcquireLease()) {
                return;
            }
            matchService.advanceMatch(MatchService.DEMO_MATCH_ID, null, true);
        } catch (Exception ex) {
            log.error("Simulator tick failed", ex);
        }
    }

    @Transactional
    protected boolean tryAcquireLease() {
        Instant now = clock.instant();
        SimulatorLease lease = leaseRepository.findById(MatchService.DEMO_MATCH_ID).orElse(null);
        if (lease == null) {
            leaseRepository.save(new SimulatorLease(MatchService.DEMO_MATCH_ID, instanceId, 1L, now.plus(LEASE_TTL)));
            return true;
        }
        if (instanceId.equals(lease.getHolder()) || now.isAfter(lease.getExpiresAt())) {
            lease.setHolder(instanceId);
            lease.setFencingToken(lease.getFencingToken() + 1);
            lease.setExpiresAt(now.plus(LEASE_TTL));
            leaseRepository.save(lease);
            return true;
        }
        return false;
    }

    @Configuration
    @EnableScheduling
    @ConditionalOnProperty(name = "app.simulator.enabled", havingValue = "true", matchIfMissing = true)
    static class SchedulingConfig {
    }
}
