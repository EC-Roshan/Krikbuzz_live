package com.krikbuzz.live.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.krikbuzz.live.ai.AiDtos.InningsSummaryFacts;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tools.jackson.databind.ObjectMapper;

class LiveAiProviderSmokeTest {

    @Test
    @EnabledIfEnvironmentVariable(named = "AI_API_KEY", matches = ".+")
    void smokeTestsConfiguredLiveProviderModerationAndIntent() {
        String provider = System.getenv().getOrDefault("AI_PROVIDER", "gemini");
        String apiKey = System.getenv("AI_API_KEY");
        String model = System.getenv().getOrDefault("AI_MODEL",
                "groq".equalsIgnoreCase(provider) ? "llama-3.1-8b-instant" : "gemini-2.5-flash");

        HttpAiProvider client = new HttpAiProvider(
                new AiProperties(
                        provider,
                        apiKey,
                        model,
                        8000,
                        "https://generativelanguage.googleapis.com/v1beta",
                        "https://api.groq.com/openai/v1",
                        false,
                        1000,
                        5,
                        5
                ),
                new ObjectMapper()
        );

        ModerationResult mod = client.moderate(new ModerationRequest("What a great boundary!"));
        assertThat(mod.isApproved()).isTrue();

        ModerationResult abuse = client.moderate(new ModerationRequest("You are a stupid idiot, shut up!"));
        assertThat(abuse.isApproved()).isFalse();

        var intent = client.classifyQuestionIntent("Who is the top scorer?");
        assertThat(intent.intent()).isEqualTo(MatchQuestionIntent.TOP_SCORER);

        var summary = client.generateInningsSummary(new InningsSummaryFacts(
                UUID.randomUUID(),
                "demo",
                UUID.randomUUID(),
                1,
                "Crimson Falcons",
                "Azure Royals",
                173,
                5,
                "20.0",
                null,
                16,
                6,
                "Harshvardhan Roy",
                56,
                "Arjun Verma",
                2,
                30,
                "Crimson Falcons scored 173/5 in 20.0 overs."
        ));
        assertThat(summary.highlights()).hasSize(3);
    }
}
