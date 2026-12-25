package com.krikbuzz.live.realtime;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class RealtimeMetrics {

    private final AtomicInteger activeSessions = new AtomicInteger(0);
    private final AtomicLong deliveredEvents = new AtomicLong(0);
    private final AtomicLong replayGaps = new AtomicLong(0);
    private final AtomicLong duplicateEvents = new AtomicLong(0);
    private final AtomicLong queueOverflows = new AtomicLong(0);
    private final AtomicLong lastPublishLagMs = new AtomicLong(0);

    private final Counter deliveredCounter;
    private final Counter gapCounter;
    private final Counter duplicateCounter;
    private final Counter overflowCounter;
    private final Timer publishLagTimer;

    public RealtimeMetrics(@Autowired(required = false) MeterRegistry registry) {
        if (registry != null) {
            Gauge.builder("krikbuzz.ws.sessions.active", activeSessions, AtomicInteger::get).register(registry);
            Gauge.builder("krikbuzz.ws.publish.lag.last_ms", lastPublishLagMs, AtomicLong::get).register(registry);
            this.deliveredCounter = Counter.builder("krikbuzz.ws.events.delivered").register(registry);
            this.gapCounter = Counter.builder("krikbuzz.ws.replay.gaps").register(registry);
            this.duplicateCounter = Counter.builder("krikbuzz.ws.events.duplicate").register(registry);
            this.overflowCounter = Counter.builder("krikbuzz.ws.queue.overflows").register(registry);
            this.publishLagTimer = Timer.builder("krikbuzz.ws.publish.lag").register(registry);
        } else {
            this.deliveredCounter = null;
            this.gapCounter = null;
            this.duplicateCounter = null;
            this.overflowCounter = null;
            this.publishLagTimer = null;
        }
    }

    public void setActiveSessions(int count) {
        activeSessions.set(count);
    }

    public int getActiveSessions() {
        return activeSessions.get();
    }

    public void recordDelivered() {
        deliveredEvents.incrementAndGet();
        if (deliveredCounter != null) deliveredCounter.increment();
    }

    public long getDeliveredEvents() {
        return deliveredEvents.get();
    }

    public void recordReplayGap() {
        replayGaps.incrementAndGet();
        if (gapCounter != null) gapCounter.increment();
    }

    public long getReplayGaps() {
        return replayGaps.get();
    }

    public void recordDuplicate() {
        duplicateEvents.incrementAndGet();
        if (duplicateCounter != null) duplicateCounter.increment();
    }

    public long getDuplicateEvents() {
        return duplicateEvents.get();
    }

    public void recordQueueOverflow() {
        queueOverflows.incrementAndGet();
        if (overflowCounter != null) overflowCounter.increment();
    }

    public long getQueueOverflows() {
        return queueOverflows.get();
    }

    public void recordPublishLagMs(long lagMs) {
        long clamped = Math.max(0L, lagMs);
        lastPublishLagMs.set(clamped);
        if (publishLagTimer != null) {
            publishLagTimer.record(Duration.ofMillis(clamped));
        }
    }

    public long getLastPublishLagMs() {
        return lastPublishLagMs.get();
    }
}
