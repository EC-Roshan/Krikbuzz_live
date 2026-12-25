package com.krikbuzz.live.prediction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "prediction_points")
public class PredictionPoints {

    @Id
    private UUID id;

    @Column(name = "prediction_id", nullable = false, unique = true)
    private UUID predictionId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "cycle_id", nullable = false)
    private UUID cycleId;

    @Column(nullable = false)
    private short points;

    @Column(name = "awarded_at", nullable = false)
    private Instant awardedAt;

    protected PredictionPoints() {
    }

    public PredictionPoints(UUID id, UUID predictionId, UUID userId, UUID cycleId, short points, Instant awardedAt) {
        this.id = id;
        this.predictionId = predictionId;
        this.userId = userId;
        this.cycleId = cycleId;
        this.points = points;
        this.awardedAt = awardedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPredictionId() {
        return predictionId;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getCycleId() {
        return cycleId;
    }

    public short getPoints() {
        return points;
    }

    public Instant getAwardedAt() {
        return awardedAt;
    }
}
