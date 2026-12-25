package com.krikbuzz.live.ai;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "commentary")
public class Commentary {

    @Id
    @Column(name = "ball_id")
    private UUID ballId;

    @Column(name = "match_id", nullable = false)
    private String matchId;

    @Column(name = "cycle_id", nullable = false)
    private UUID cycleId;

    @Column(name = "ball_seq", nullable = false)
    private long ballSeq;

    @Column(name = "commentary_text", nullable = false, length = 280)
    private String commentaryText;

    @Column(nullable = false, length = 16)
    private String source;

    @Column(nullable = false, length = 32)
    private String provider;

    @Column(nullable = false, length = 80)
    private String model;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "input_hash", nullable = false, length = 64, columnDefinition = "char(64)")
    private String inputHash;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    @Column(nullable = false, length = 16)
    private String status;

    protected Commentary() {
    }

    public Commentary(
            UUID ballId,
            String matchId,
            UUID cycleId,
            long ballSeq,
            String commentaryText,
            String source,
            String provider,
            String model,
            String inputHash,
            Instant generatedAt,
            String status
    ) {
        this.ballId = ballId;
        this.matchId = matchId;
        this.cycleId = cycleId;
        this.ballSeq = ballSeq;
        this.commentaryText = commentaryText;
        this.source = source;
        this.provider = provider;
        this.model = model;
        this.inputHash = inputHash;
        this.generatedAt = generatedAt;
        this.status = status;
    }

    public UUID getBallId() { return ballId; }
    public String getMatchId() { return matchId; }
    public UUID getCycleId() { return cycleId; }
    public long getBallSeq() { return ballSeq; }
    public String getCommentaryText() { return commentaryText; }
    public void setCommentaryText(String commentaryText) { this.commentaryText = commentaryText; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getInputHash() { return inputHash; }
    public void setInputHash(String inputHash) { this.inputHash = inputHash; }
    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
