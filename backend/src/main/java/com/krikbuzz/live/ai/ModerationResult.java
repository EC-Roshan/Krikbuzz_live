package com.krikbuzz.live.ai;

public record ModerationResult(
        Decision decision,
        Category category,
        String reason,
        String model
) {
    public enum Decision {
        APPROVE,
        BLOCK
    }

    public enum Category {
        NONE,
        HARASSMENT,
        THREATS,
        HATE_SPEECH,
        ABUSE,
        SPAM
    }

    public boolean isApproved() {
        return decision == Decision.APPROVE;
    }
}
