package com.krikbuzz.live.match;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "matches")
public class Match {

    @Id
    private String id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "current_cycle_id")
    private UUID currentCycleId;

    @Column(name = "last_seq", nullable = false)
    private long lastSeq;

    @Column(name = "next_due_at")
    private Instant nextDueAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Match() {
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public UUID getCurrentCycleId() {
        return currentCycleId;
    }

    public void setCurrentCycleId(UUID currentCycleId) {
        this.currentCycleId = currentCycleId;
    }

    public long getLastSeq() {
        return lastSeq;
    }

    public void setLastSeq(long lastSeq) {
        this.lastSeq = lastSeq;
    }

    public Instant getNextDueAt() {
        return nextDueAt;
    }

    public void setNextDueAt(Instant nextDueAt) {
        this.nextDueAt = nextDueAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
