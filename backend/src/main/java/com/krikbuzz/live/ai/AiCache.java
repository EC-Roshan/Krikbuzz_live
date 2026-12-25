package com.krikbuzz.live.ai;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "ai_cache")
public class AiCache {

    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "input_hash", length = 64, columnDefinition = "char(64)")
    private String inputHash;

    @Column(nullable = false, length = 80)
    private String model;

    @Column(name = "prompt_version", nullable = false, length = 16)
    private String promptVersion;

    @Column(nullable = false, length = 280)
    private String text;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AiCache() {
    }

    public AiCache(String inputHash, String model, String promptVersion, String text, Instant createdAt) {
        this.inputHash = inputHash;
        this.model = model;
        this.promptVersion = promptVersion;
        this.text = text;
        this.createdAt = createdAt;
    }

    public String getInputHash() { return inputHash; }
    public String getModel() { return model; }
    public String getPromptVersion() { return promptVersion; }
    public String getText() { return text; }
    public Instant getCreatedAt() { return createdAt; }
}
