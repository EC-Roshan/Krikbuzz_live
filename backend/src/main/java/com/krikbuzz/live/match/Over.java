package com.krikbuzz.live.match;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "overs")
public class Over {

    @Id
    private UUID id;

    @Column(name = "innings_id", nullable = false)
    private UUID inningsId;

    @Column(name = "over_number", nullable = false)
    private short overNumber;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "legal_count", nullable = false)
    private short legalCount;

    @Column(nullable = false)
    private int runs;

    @Column(name = "locked_at")
    private Instant lockedAt;

    @Column(name = "settled_at")
    private Instant settledAt;

    protected Over() {
    }

    public Over(UUID id, UUID inningsId, short overNumber, String status) {
        this.id = id;
        this.inningsId = inningsId;
        this.overNumber = overNumber;
        this.status = status;
        this.legalCount = 0;
        this.runs = 0;
    }

    public UUID getId() {
        return id;
    }

    public UUID getInningsId() {
        return inningsId;
    }

    public short getOverNumber() {
        return overNumber;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public short getLegalCount() {
        return legalCount;
    }

    public void setLegalCount(short legalCount) {
        this.legalCount = legalCount;
    }

    public int getRuns() {
        return runs;
    }

    public void setRuns(int runs) {
        this.runs = runs;
    }

    public Instant getLockedAt() {
        return lockedAt;
    }

    public void setLockedAt(Instant lockedAt) {
        this.lockedAt = lockedAt;
    }

    public Instant getSettledAt() {
        return settledAt;
    }

    public void setSettledAt(Instant settledAt) {
        this.settledAt = settledAt;
    }
}
