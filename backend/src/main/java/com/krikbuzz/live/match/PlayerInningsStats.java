package com.krikbuzz.live.match;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "player_innings_stats")
public class PlayerInningsStats {

    @Id
    private UUID id;

    @Column(name = "innings_id", nullable = false)
    private UUID inningsId;

    @Column(name = "player_id", nullable = false)
    private UUID playerId;

    @Column(name = "bat_runs", nullable = false)
    private int batRuns;

    @Column(name = "bat_balls", nullable = false)
    private int batBalls;

    @Column(nullable = false)
    private int fours;

    @Column(nullable = false)
    private int sixes;

    @Column(name = "bowl_legal_balls", nullable = false)
    private int bowlLegalBalls;

    @Column(name = "bowl_runs", nullable = false)
    private int bowlRuns;

    @Column(name = "bowl_wickets", nullable = false)
    private int bowlWickets;

    @Column(length = 32)
    private String dismissal;

    protected PlayerInningsStats() {
    }

    public PlayerInningsStats(UUID id, UUID inningsId, UUID playerId) {
        this.id = id;
        this.inningsId = inningsId;
        this.playerId = playerId;
    }

    public UUID getId() {
        return id;
    }

    public UUID getInningsId() {
        return inningsId;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public int getBatRuns() {
        return batRuns;
    }

    public void setBatRuns(int batRuns) {
        this.batRuns = batRuns;
    }

    public int getBatBalls() {
        return batBalls;
    }

    public void setBatBalls(int batBalls) {
        this.batBalls = batBalls;
    }

    public int getFours() {
        return fours;
    }

    public void setFours(int fours) {
        this.fours = fours;
    }

    public int getSixes() {
        return sixes;
    }

    public void setSixes(int sixes) {
        this.sixes = sixes;
    }

    public int getBowlLegalBalls() {
        return bowlLegalBalls;
    }

    public void setBowlLegalBalls(int bowlLegalBalls) {
        this.bowlLegalBalls = bowlLegalBalls;
    }

    public int getBowlRuns() {
        return bowlRuns;
    }

    public void setBowlRuns(int bowlRuns) {
        this.bowlRuns = bowlRuns;
    }

    public int getBowlWickets() {
        return bowlWickets;
    }

    public void setBowlWickets(int bowlWickets) {
        this.bowlWickets = bowlWickets;
    }

    public String getDismissal() {
        return dismissal;
    }

    public void setDismissal(String dismissal) {
        this.dismissal = dismissal;
    }
}
