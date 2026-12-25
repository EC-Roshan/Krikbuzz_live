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
@Table(name = "ai_jobs")
public class AiJob {

    @Id
    private UUID id;

    @Column(nullable = false, length = 32)
    private String type;

    @Column(name = "reference_id", nullable = false)
    private UUID referenceId;

    @Column(nullable = false, length = 16)
    private String status;

    @Column(nullable = false)
    private int attempts;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "lease_until")
    private Instant leaseUntil;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "input_hash", length = 64, columnDefinition = "char(64)")
    private String inputHash;

    @Column(name = "last_error_code", length = 64)
    private String lastErrorCode;

    @Column(name = "claim_token")
    private UUID claimToken;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AiJob() {
    }

    public AiJob(UUID id, String type, UUID referenceId, Instant now) {
        this.id = id;
        this.type = type;
        this.referenceId = referenceId;
        this.status = "READY";
        this.attempts = 0;
        this.nextAttemptAt = now;
        this.createdAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public UUID getReferenceId() {
        return referenceId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getAttempts() {
        return attempts;
    }

    public void setAttempts(int attempts) {
        this.attempts = attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public void setNextAttemptAt(Instant nextAttemptAt) {
        this.nextAttemptAt = nextAttemptAt;
    }

    public Instant getLeaseUntil() {
        return leaseUntil;
    }

    public void setLeaseUntil(Instant leaseUntil) {
        this.leaseUntil = leaseUntil;
    }

    public String getInputHash() {
        return inputHash;
    }

    public void setInputHash(String inputHash) {
        this.inputHash = inputHash;
    }

    public String getLastErrorCode() {
        return lastErrorCode;
    }

    public void setLastErrorCode(String lastErrorCode) {
        this.lastErrorCode = lastErrorCode;
    }

    public UUID getClaimToken() {
        return claimToken;
    }

    public void setClaimToken(UUID claimToken) {
        this.claimToken = claimToken;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
