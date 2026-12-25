package com.krikbuzz.live.match;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "match_cycles")
public class MatchCycle {

    @Id
    private UUID id;

    @Column(name = "match_id", nullable = false)
    private String matchId;

    @Column(name = "cycle_number", nullable = false)
    private long cycleNumber;

    @Column(name = "home_team_id", nullable = false)
    private UUID homeTeamId;

    @Column(name = "away_team_id", nullable = false)
    private UUID awayTeamId;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(name = "winner_team_id")
    private UUID winnerTeamId;

    @Column(name = "result_summary")
    private String resultSummary;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    protected MatchCycle() {
    }

    public MatchCycle(
            UUID id,
            String matchId,
            long cycleNumber,
            UUID homeTeamId,
            UUID awayTeamId,
            String status,
            Instant startedAt
    ) {
        this.id = id;
        this.matchId = matchId;
        this.cycleNumber = cycleNumber;
        this.homeTeamId = homeTeamId;
        this.awayTeamId = awayTeamId;
        this.status = status;
        this.startedAt = startedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getMatchId() {
        return matchId;
    }

    public long getCycleNumber() {
        return cycleNumber;
    }

    public UUID getHomeTeamId() {
        return homeTeamId;
    }

    public UUID getAwayTeamId() {
        return awayTeamId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public UUID getWinnerTeamId() {
        return winnerTeamId;
    }

    public void setWinnerTeamId(UUID winnerTeamId) {
        this.winnerTeamId = winnerTeamId;
    }

    public String getResultSummary() {
        return resultSummary;
    }

    public void setResultSummary(String resultSummary) {
        this.resultSummary = resultSummary;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(Instant endedAt) {
        this.endedAt = endedAt;
    }
}
