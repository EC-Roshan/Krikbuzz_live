package com.krikbuzz.live.ai;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "innings_summary")
public class InningsSummary {

    @Id
    @Column(name = "innings_id")
    private UUID inningsId;

    @Column(name = "match_id", nullable = false)
    private String matchId;

    @Column(name = "cycle_id", nullable = false)
    private UUID cycleId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private List<String> highlights;

    @Column(nullable = false, length = 16)
    private String source;

    @Column(nullable = false, length = 80)
    private String model;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    protected InningsSummary() {
    }

    public InningsSummary(
            UUID inningsId,
            String matchId,
            UUID cycleId,
            List<String> highlights,
            String source,
            String model,
            Instant generatedAt
    ) {
        this.inningsId = inningsId;
        this.matchId = matchId;
        this.cycleId = cycleId;
        this.highlights = highlights;
        this.source = source;
        this.model = model;
        this.generatedAt = generatedAt;
    }

    public UUID getInningsId() { return inningsId; }
    public String getMatchId() { return matchId; }
    public UUID getCycleId() { return cycleId; }
    public List<String> getHighlights() { return highlights; }
    public String getSource() { return source; }
    public String getModel() { return model; }
    public Instant getGeneratedAt() { return generatedAt; }
}
