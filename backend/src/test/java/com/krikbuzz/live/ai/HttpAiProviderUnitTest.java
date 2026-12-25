package com.krikbuzz.live.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.krikbuzz.live.ai.ModerationResult.Category;
import com.krikbuzz.live.ai.ModerationResult.Decision;
import com.krikbuzz.live.exception.ServiceUnavailableException;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class HttpAiProviderUnitTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void failsClosedWhenApiKeyMissingOrResponseInvalid() {
        HttpAiProvider unconfigured = new HttpAiProvider(
                new AiProperties("gemini", "", "gemini-2.5-flash", 1000, "http://localhost:1", "http://localhost:1", false, 1000, 5, 5),
                objectMapper
        );
        assertThatThrownBy(() -> unconfigured.moderate(new ModerationRequest("hello")))
                .isInstanceOf(ServiceUnavailableException.class);

        HttpAiProvider parser = new HttpAiProvider(
                new AiProperties("gemini", "dummy", "gemini-2.5-flash", 1000, "http://localhost:1", "http://localhost:1", false, 1000, 5, 5),
                objectMapper
        );
        assertThatThrownBy(() -> parser.parseModerationJson("not-json", "gemini-2.5-flash"))
                .isInstanceOf(ServiceUnavailableException.class);
        assertThatThrownBy(() -> parser.parseModerationJson("{\"decision\":\"UNKNOWN\",\"category\":\"NONE\"}", "gemini-2.5-flash"))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void parsesValidApproveAndBlockFromLocalMockServerAndFailsClosedOnTimeout() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        int port = server.getAddress().getPort();
        server.createContext("/chat/completions", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String decisionJson;
            if (body.contains("TIMEOUT_TEST")) {
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException ignored) {
                }
                decisionJson = "{\"choices\":[{\"message\":{\"content\":\"{}\"}}]}";
            } else if (body.contains("ABUSE_TEST")) {
                decisionJson = """
                        {"choices":[{"message":{"content":"{\\"decision\\":\\"BLOCK\\",\\"category\\":\\"ABUSE\\",\\"reason\\":\\"abusive\\"}"}}]}
                        """;
            } else {
                decisionJson = """
                        {"choices":[{"message":{"content":"{\\"decision\\":\\"APPROVE\\",\\"category\\":\\"NONE\\",\\"reason\\":\\"safe\\"}"}}]}
                        """;
            }
            byte[] out = decisionJson.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, out.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(out);
            }
        });
        server.start();

        try {
            String baseUrl = "http://localhost:" + port;
            HttpAiProvider groq = new HttpAiProvider(
                    new AiProperties("groq", "test-key", "llama-3.1-8b-instant", 600, baseUrl, baseUrl, false, 1000, 5, 5),
                    objectMapper
            );

            ModerationResult approved = groq.moderate(new ModerationRequest("Great six!"));
            assertThat(approved.decision()).isEqualTo(Decision.APPROVE);
            assertThat(approved.category()).isEqualTo(Category.NONE);

            ModerationResult blocked = groq.moderate(new ModerationRequest("ABUSE_TEST"));
            assertThat(blocked.decision()).isEqualTo(Decision.BLOCK);
            assertThat(blocked.category()).isEqualTo(Category.ABUSE);

            assertThatThrownBy(() -> groq.moderate(new ModerationRequest("TIMEOUT_TEST")))
                    .isInstanceOf(ServiceUnavailableException.class);
        } finally {
            server.stop(0);
        }
    }
}
