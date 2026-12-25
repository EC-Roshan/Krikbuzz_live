package com.krikbuzz.live.simulator;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "simulator_lease")
public class SimulatorLease {

    @Id
    @Column(name = "match_id")
    private String matchId;

    @Column(nullable = false, length = 128)
    private String holder;

    @Column(name = "fencing_token", nullable = false)
    private long fencingToken;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected SimulatorLease() {
    }

    public SimulatorLease(String matchId, String holder, long fencingToken, Instant expiresAt) {
        this.matchId = matchId;
        this.holder = holder;
        this.fencingToken = fencingToken;
        this.expiresAt = expiresAt;
    }

    public String getMatchId() {
        return matchId;
    }

    public String getHolder() {
        return holder;
    }

    public void setHolder(String holder) {
        this.holder = holder;
    }

    public long getFencingToken() {
        return fencingToken;
    }

    public void setFencingToken(long fencingToken) {
        this.fencingToken = fencingToken;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }
}
