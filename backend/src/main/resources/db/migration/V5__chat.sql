CREATE TABLE chat_messages (
    id UUID PRIMARY KEY,
    match_id TEXT NOT NULL REFERENCES matches(id),
    user_id UUID NOT NULL REFERENCES users(id),
    text VARCHAR(500) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    moderation_status VARCHAR(16) NOT NULL,
    moderation_model VARCHAR(80) NOT NULL,
    CONSTRAINT chk_chat_moderation_status CHECK (moderation_status = 'APPROVED'),
    CONSTRAINT chk_chat_text_length CHECK (char_length(btrim(text)) BETWEEN 1 AND 500)
);

CREATE INDEX idx_chat_messages_match_created_id
    ON chat_messages(match_id, created_at DESC, id DESC);
