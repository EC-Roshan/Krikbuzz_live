package com.krikbuzz.live.match;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "innings")
public class Innings {

    @Id
    private UUID id;

    @Column(name = "cycle_id", nullable = false)
    private UUID cycleId;

    @Column(name = "innings_no", nullable = false)
    private short inningsNo;

    @Column(name = "batting_team_id", nullable = false)
    private UUID battingTeamId;

    @Column(name = "bowling_team_id", nullable = false)
    private UUID bowlingTeamId;

    @Column(nullable = false)
    private int runs;

    @Column(nullable = false)
    private short wickets;

    @Column(name = "legal_balls", nullable = false)
    private int legalBalls;

    @Column
    private Integer target;

    @Column(name = "striker_id", nullable = false)
    private UUID strikerId;

    @Column(name = "non_striker_id", nullable = false)
    private UUID nonStrikerId;

    @Column(name = "bowler_id", nullable = false)
    private UUID bowlerId;

    @Column(name = "free_hit", nullable = false)
    private boolean freeHit;

    @Column(nullable = false, length = 16)
    private String status;

    protected Innings() {
    }

    public Innings(
            UUID id,
            UUID cycleId,
            short inningsNo,
            UUID battingTeamId,
            UUID bowlingTeamId,
            Integer target,
            UUID strikerId,
            UUID nonStrikerId,
            UUID bowlerId
    ) {
        this.id = id;
        this.cycleId = cycleId;
        this.inningsNo = inningsNo;
        this.battingTeamId = battingTeamId;
        this.bowlingTeamId = bowlingTeamId;
        this.runs = 0;
        this.wickets = 0;
        this.legalBalls = 0;
        this.target = target;
        this.strikerId = strikerId;
        this.nonStrikerId = nonStrikerId;
        this.bowlerId = bowlerId;
        this.freeHit = false;
        this.status = "LIVE";
    }

    public UUID getId() {
        return id;
    }

    public UUID getCycleId() {
        return cycleId;
    }

    public short getInningsNo() {
        return inningsNo;
    }

    public UUID getBattingTeamId() {
        return battingTeamId;
    }

    public UUID getBowlingTeamId() {
        return bowlingTeamId;
    }

    public int getRuns() {
        return runs;
    }

    public void setRuns(int runs) {
        this.runs = runs;
    }

    public short getWickets() {
        return wickets;
    }

    public void setWickets(short wickets) {
        this.wickets = wickets;
    }

    public int getLegalBalls() {
        return legalBalls;
    }

    public void setLegalBalls(int legalBalls) {
        this.legalBalls = legalBalls;
    }

    public Integer getTarget() {
        return target;
    }

    public UUID getStrikerId() {
        return strikerId;
    }

    public void setStrikerId(UUID strikerId) {
        this.strikerId = strikerId;
    }

    public UUID getNonStrikerId() {
        return nonStrikerId;
    }

    public void setNonStrikerId(UUID nonStrikerId) {
        this.nonStrikerId = nonStrikerId;
    }

    public UUID getBowlerId() {
        return bowlerId;
    }

    public void setBowlerId(UUID bowlerId) {
        this.bowlerId = bowlerId;
    }

    public boolean isFreeHit() {
        return freeHit;
    }

    public void setFreeHit(boolean freeHit) {
        this.freeHit = freeHit;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
