package com.krikbuzz.live.prediction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "predictions")
public class Prediction {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "cycle_id", nullable = false)
    private UUID cycleId;

    @Column(name = "innings_id", nullable = false)
    private UUID inningsId;

    @Column(name = "over_id", nullable = false)
    private UUID overId;

    @Column(nullable = false, length = 5)
    private String bucket;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PredictionStatus status;

    @Column
    private Short points;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "settled_at")
    private Instant settledAt;

    protected Prediction() {
    }

    public Prediction(
            UUID id,
            UUID userId,
            UUID cycleId,
            UUID inningsId,
            UUID overId,
            String bucket,
            Instant createdAt
    ) {
        this.id = id;
        this.userId = userId;
        this.cycleId = cycleId;
        this.inningsId = inningsId;
        this.overId = overId;
        this.bucket = bucket;
        this.status = PredictionStatus.PENDING;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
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

    public String getBucket() {
        return bucket;
    }

    public PredictionStatus getStatus() {
        return status;
    }

    public void setStatus(PredictionStatus status) {
        this.status = status;
    }

    public Short getPoints() {
        return points;
    }

    public void setPoints(Short points) {
        this.points = points;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getSettledAt() {
        return settledAt;
    }

    public void setSettledAt(Instant settledAt) {
        this.settledAt = settledAt;
    }
}
