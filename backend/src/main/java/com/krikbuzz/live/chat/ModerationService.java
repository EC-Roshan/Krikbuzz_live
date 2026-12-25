package com.krikbuzz.live.chat;

import com.krikbuzz.live.ai.AiProvider;
import com.krikbuzz.live.ai.ModerationRequest;
import com.krikbuzz.live.ai.ModerationResult;
import com.krikbuzz.live.exception.ModerationBlockedException;
import org.springframework.stereotype.Service;

@Service
public class ModerationService {

    private final AiProvider aiProvider;

    public ModerationService(AiProvider aiProvider) {
        this.aiProvider = aiProvider;
    }

    public ModerationResult moderateAndEnforce(String text) {
        ModerationResult result = aiProvider.moderate(new ModerationRequest(text));
        if (!result.isApproved()) {
            throw new ModerationBlockedException("Message blocked by moderation (" + result.category().name() + ")");
        }
        return result;
    }
}
