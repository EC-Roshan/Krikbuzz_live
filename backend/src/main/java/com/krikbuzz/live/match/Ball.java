package com.krikbuzz.live.match;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "balls")
public class Ball {

    @Id
    private UUID id;

    @Column(name = "match_id", nullable = false)
    private String matchId;

    @Column(name = "cycle_id", nullable = false)
    private UUID cycleId;

    @Column(name = "innings_id", nullable = false)
    private UUID inningsId;

    @Column(name = "over_id", nullable = false)
    private UUID overId;

    @Column(nullable = false)
    private long seq;

    @Column(name = "delivery_no", nullable = false)
    private short deliveryNo;

    @Column(nullable = false)
    private boolean legal;

    @Column(name = "legal_balls_after", nullable = false)
    private int legalBallsAfter;

    @Column(name = "batter_id", nullable = false)
    private UUID batterId;

    @Column(name = "bowler_id", nullable = false)
    private UUID bowlerId;

    @Column(name = "bat_runs", nullable = false)
    private short batRuns;

    @Column(nullable = false)
    private short extras;

    @Column(name = "extra_type", nullable = false, length = 16)
    private String extraType;

    @Column(nullable = false)
    private boolean wicket;

    @Column(name = "dismissal_type", length = 16)
    private String dismissalType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "score_after", nullable = false, columnDefinition = "jsonb")
    private ScoreAfterSnapshot scoreAfter;

    @Column(name = "committed_at", nullable = false)
    private Instant committedAt;

    protected Ball() {
    }

    public Ball(
            UUID id,
            String matchId,
            UUID cycleId,
            UUID inningsId,
            UUID overId,
            long seq,
            short deliveryNo,
            boolean legal,
            int legalBallsAfter,
            UUID batterId,
            UUID bowlerId,
            short batRuns,
            short extras,
            String extraType,
            boolean wicket,
            String dismissalType,
            ScoreAfterSnapshot scoreAfter,
            Instant committedAt
    ) {
        this.id = id;
        this.matchId = matchId;
        this.cycleId = cycleId;
        this.inningsId = inningsId;
        this.overId = overId;
        this.seq = seq;
        this.deliveryNo = deliveryNo;
        this.legal = legal;
        this.legalBallsAfter = legalBallsAfter;
        this.batterId = batterId;
        this.bowlerId = bowlerId;
        this.batRuns = batRuns;
        this.extras = extras;
        this.extraType = extraType;
        this.wicket = wicket;
        this.dismissalType = dismissalType;
        this.scoreAfter = scoreAfter;
        this.committedAt = committedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getMatchId() {
        return matchId;
    }

    public UUID getCycleId() {
        return cycleId;
    }

    public UUID getInningsId() {
        return inningsId;
    }

    public UUID getOverId() {
        return overId;
    }

    public long getSeq() {
        return seq;
    }

    public short getDeliveryNo() {
        return deliveryNo;
    }

    public boolean isLegal() {
        return legal;
    }

    public int getLegalBallsAfter() {
        return legalBallsAfter;
    }

    public UUID getBatterId() {
        return batterId;
    }

    public UUID getBowlerId() {
        return bowlerId;
    }

    public short getBatRuns() {
        return batRuns;
    }

    public short getExtras() {
        return extras;
    }

    public String getExtraType() {
        return extraType;
    }

    public boolean isWicket() {
        return wicket;
    }

    public String getDismissalType() {
        return dismissalType;
    }

    public ScoreAfterSnapshot getScoreAfter() {
        return scoreAfter;
    }

    public Instant getCommittedAt() {
        return committedAt;
    }
}
