package com.krikbuzz.live.ai;

import com.krikbuzz.live.ai.AiDtos.BallFacts;
import com.krikbuzz.live.ai.AiDtos.CommentaryAiResult;
import com.krikbuzz.live.ai.AiDtos.InningsSummaryAiResult;
import com.krikbuzz.live.ai.AiDtos.InningsSummaryFacts;
import com.krikbuzz.live.ai.AiDtos.IntentClassificationResult;

public interface AiProvider {
    ModerationResult moderate(ModerationRequest request);

    CommentaryAiResult generateCommentary(BallFacts facts);

    IntentClassificationResult classifyQuestionIntent(String question);

    InningsSummaryAiResult generateInningsSummary(InningsSummaryFacts facts);
}
