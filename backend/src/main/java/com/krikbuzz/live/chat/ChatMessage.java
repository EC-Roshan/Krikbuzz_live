package com.krikbuzz.live.chat;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "chat_messages")
public class ChatMessage {

    @Id
    private UUID id;

    @Column(name = "match_id", nullable = false)
    private String matchId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false, length = 500)
    private String text;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "moderation_status", nullable = false, length = 16)
    private String moderationStatus;

    @Column(name = "moderation_model", nullable = false, length = 80)
    private String moderationModel;

    protected ChatMessage() {
    }

    public ChatMessage(
            UUID id,
            String matchId,
            UUID userId,
            String text,
            Instant createdAt,
            String moderationStatus,
            String moderationModel
    ) {
        this.id = id;
        this.matchId = matchId;
        this.userId = userId;
        this.text = text;
        this.createdAt = createdAt;
        this.moderationStatus = moderationStatus;
        this.moderationModel = moderationModel;
    }

    public UUID getId() {
        return id;
    }

    public String getMatchId() {
        return matchId;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getText() {
        return text;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getModerationStatus() {
        return moderationStatus;
    }

    public String getModerationModel() {
        return moderationModel;
    }
}
