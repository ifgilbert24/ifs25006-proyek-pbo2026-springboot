package org.delcom.ifs25006springbootpayroll;

import com.sun.net.httpserver.HttpServer;
import org.delcom.ifs25006springbootpayroll.adapter.ai.OpenAiCompatibleGateway;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.AiChatMessage;
import org.delcom.ifs25006springbootpayroll.domain.model.AiHealthStatus;
import org.delcom.ifs25006springbootpayroll.domain.model.AiMessageRole;
import org.delcom.ifs25006springbootpayroll.domain.model.AiRequest;
import org.delcom.ifs25006springbootpayroll.domain.model.AiResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Authenticator;
import java.net.CookieHandler;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OpenAiCompatibleGatewayTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void isEnabledChecksConfigAndPlaceholders() {
        assertFalse(new OpenAiCompatibleGateway("https://ex.com/v1", "sk-1", "gpt-4o", 5, false, objectMapper).isEnabled());
        assertFalse(new OpenAiCompatibleGateway(null, "sk-1", "gpt-4o", 5, true, objectMapper).isEnabled());
        assertFalse(new OpenAiCompatibleGateway("   ", "sk-1", "gpt-4o", 5, true, objectMapper).isEnabled());
        assertFalse(new OpenAiCompatibleGateway("https://ex.com/v1", null, "gpt-4o", 5, true, objectMapper).isEnabled());
        assertFalse(new OpenAiCompatibleGateway("https://ex.com/v1", "key", "gpt-4o", 5, true, objectMapper).isEnabled());
        assertFalse(new OpenAiCompatibleGateway("https://ex.com/v1", "sk-1", null, 5, true, objectMapper).isEnabled());
        assertFalse(new OpenAiCompatibleGateway("https://ex.com/v1", "sk-1", "nama-model", 5, true, objectMapper).isEnabled());
        assertFalse(new OpenAiCompatibleGateway("https://ex.com/v1", "", "gpt-4o", 5, true, objectMapper).isEnabled());
        assertFalse(new OpenAiCompatibleGateway("https://ex.com/v1", "sk-1", "", "5".length(), true, objectMapper).isEnabled());
        assertTrue(new OpenAiCompatibleGateway("https://ex.com/v1", "sk-1", "gpt-4o", 5, true, objectMapper).isEnabled());
    }

    @Test
    void completeDisabledThrowsValidationExceptionAndHealthReportsDisabled() {
        OpenAiCompatibleGateway gw = new OpenAiCompatibleGateway("https://ex.com/v1", "key", "nama-model", 5, true, objectMapper);
        assertThrows(ValidationException.class, () -> gw.complete("sys", "usr"));
        AiHealthStatus health = gw.health();
        assertFalse(health.enabled());
        assertFalse(health.reachable());
        assertTrue(health.message().contains("OPENAI_KEY"));
        assertTrue(health.message().contains("OPENAI_MODEL"));

        OpenAiCompatibleGateway flagOff = new OpenAiCompatibleGateway("https://ex.com/v1", "sk-1", "gpt-4o", 5, false, objectMapper);
        assertTrue(flagOff.statusSummary().message().contains("AI_ENABLED=false"));

        OpenAiCompatibleGateway emptyAll = new OpenAiCompatibleGateway("", "", "", 5, true, objectMapper);
        AiHealthStatus emptySummary = emptyAll.statusSummary();
        assertEquals("(belum diatur)", emptySummary.model());
        assertTrue(emptySummary.message().contains("OPENAI_ENDPOINT"));
        assertTrue(emptySummary.message().contains("OPENAI_KEY"));
        assertTrue(emptySummary.message().contains("OPENAI_MODEL"));

        OpenAiCompatibleGateway missingEndpoint = new OpenAiCompatibleGateway("", "sk-1", "gpt-4o", 5, true, objectMapper);
        assertEquals("Belum dikonfigurasi di .env/server: OPENAI_ENDPOINT.", missingEndpoint.statusSummary().message());

        OpenAiCompatibleGateway ready = new OpenAiCompatibleGateway("https://ex.com/v1", "sk-1", "gpt-4o", 5, true, objectMapper);
        AiHealthStatus readySummary = ready.statusSummary();
        assertTrue(readySummary.enabled());
        assertTrue(readySummary.reachable());
        assertEquals("gpt-4o", readySummary.model());
    }

    @Test
    void completeStreamRetryCircuitBreakerAndHealthWorkEndToEnd() throws Exception {
        AtomicInteger retryCounter = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            int status = 200;
            String resp;
            if (body.contains("\"stream\":true")) {
                if (body.contains("fallback-400")) {
                    status = 400;
                    resp = "{\"error\":\"no stream\"}";
                } else if (body.contains("fallback-422")) {
                    status = 422;
                    resp = "{\"error\":\"unprocessable\"}";
                } else if (body.contains("stream-500")) {
                    status = 500;
                    resp = "{\"error\":\"boom\"}";
                } else if (body.contains("stream-empty")) {
                    resp = "event: ping\n\ndata: \ndata: {bad-json}\ndata: {\"choices\":[{\"delta\":{\"content\":\"\"}}]}\ndata: [DONE]\n";
                } else {
                    resp = "data: {\"choices\":[{\"delta\":{\"content\":\"Halo \"}}]}\n"
                            + "data: {\"choices\":[{\"delta\":{\"content\":\"Copilot.\"}}]}\n"
                            + "data: [DONE]\n";
                }
            } else if (body.contains("retry-429") && retryCounter.getAndIncrement() == 0) {
                status = 429;
                resp = "{\"error\":\"rate limit\"}";
            } else if (body.contains("err-500")) {
                status = 500;
                resp = "{\"error\":\"fail\"}";
            } else if (body.contains("blank-content")) {
                resp = "{\"choices\":[{\"message\":{\"content\":\"   \"}}]}";
            } else if (body.contains("bad-json")) {
                resp = "{not-json";
            } else if (body.contains("fallback-400") || body.contains("fallback-422")) {
                resp = "{\"choices\":[{\"message\":{\"content\":\"Fallback OK\"}}],\"usage\":{\"prompt_tokens\":5,\"completion_tokens\":2}}";
            } else {
                resp = "{\"choices\":[{\"message\":{\"content\":\"  Ringkasan aman.  \"}}],\"usage\":{\"prompt_tokens\":12,\"completion_tokens\":8}}";
            }
            byte[] bytes = resp.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        try {
            String base = "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
            HttpClient realClient = HttpClient.newHttpClient();
            OpenAiCompatibleGateway gw = new OpenAiCompatibleGateway(
                    base + "/", "sk-real", "gpt-test",
                    new OpenAiCompatibleGateway.GatewayOptions(5, true, true, 0, 1L),
                    realClient, objectMapper, Clock.systemUTC()
            );
            assertEquals("Ringkasan aman.", gw.complete("sys", "ok"));
            assertTrue(gw.complete(new AiRequest(
                    List.of(new AiChatMessage(AiMessageRole.USER, "ping")), 0.1, 0, "test", true
            )).promptTokens() == 12);

            // Retry 429 succeeds on second attempt
            assertEquals("Ringkasan aman.", gw.complete("sys", "retry-429"));

            // SSE stream chunks
            List<String> chunks = new ArrayList<>();
            AiResponse streamed = gw.stream(AiRequest.single("sys", "hi", "copilot"), chunks::add);
            assertEquals("Halo Copilot.", streamed.content());
            assertEquals(List.of("Halo ", "Copilot."), chunks);

            // Fallback on 400 and 422
            List<String> fbChunks = new ArrayList<>();
            assertEquals("Fallback OK", gw.stream(AiRequest.single("sys", "fallback-400", "copilot"), fbChunks::add).content());
            assertEquals("Fallback OK", gw.stream(AiRequest.single("sys", "fallback-422", "copilot"), fbChunks::add).content());

            // Stream 500 & empty stream errors
            assertThrows(ValidationException.class, () -> gw.stream(AiRequest.single("sys", "stream-500", "copilot"), s -> {}));
            assertThrows(ValidationException.class, () -> gw.stream(AiRequest.single("sys", "stream-empty", "copilot"), s -> {}));

            // Non-streaming mode delegates to complete()
            OpenAiCompatibleGateway noStreamGw = new OpenAiCompatibleGateway(
                    base, "sk-real", "gpt-test",
                    new OpenAiCompatibleGateway.GatewayOptions(5, true, false, 300, 0L),
                    realClient, objectMapper, Clock.systemUTC()
            );
            List<String> ns = new ArrayList<>();
            assertEquals("Ringkasan aman.", noStreamGw.stream(AiRequest.single("sys", "ok", "copilot"), ns::add).content());
            assertEquals(List.of("Ringkasan aman."), ns);

            assertTrue(gw.health().reachable());

            // Bad responses & circuit breaker trip after 5 failures
            MutableClock cbClock = new MutableClock("2026-12-14T10:00:00Z");
            OpenAiCompatibleGateway cbGw = new OpenAiCompatibleGateway(
                    base, "sk-real", "gpt-test",
                    new OpenAiCompatibleGateway.GatewayOptions(5, true, true, 512, 0L),
                    realClient, objectMapper, cbClock
            );
            assertThrows(ValidationException.class, () -> cbGw.complete("sys", "err-500"));
            assertThrows(ValidationException.class, () -> cbGw.complete("sys", "blank-content"));
            assertThrows(ValidationException.class, () -> cbGw.complete("sys", "bad-json"));
            assertThrows(ValidationException.class, () -> cbGw.complete("sys", "err-500"));
            assertThrows(ValidationException.class, () -> cbGw.complete("sys", "err-500"));
            // Now circuit is open for 60s
            ValidationException openEx = assertThrows(ValidationException.class, () -> cbGw.complete("sys", "ok"));
            assertTrue(openEx.getMessage().contains("pemulihan"));
            assertFalse(cbGw.health().reachable());

            // After 61s circuit resets and call succeeds
            cbClock.advanceSeconds(61);
            assertEquals("Ringkasan aman.", cbGw.complete("sys", "ok"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void completeHandlesIoAndInterruptedExceptions() {
        HttpClient ioFailClient = new FailingHttpClient(new IOException("connection refused"));
        OpenAiCompatibleGateway ioGw = new OpenAiCompatibleGateway(
                "http://127.0.0.1:1/v1", "sk-real", "gpt-test", 2, true, ioFailClient, objectMapper);
        assertThrows(ValidationException.class, () -> ioGw.complete("sys", "hi"));

        HttpClient interruptClient = new FailingHttpClient(new InterruptedException("interrupted"));
        OpenAiCompatibleGateway intGw = new OpenAiCompatibleGateway(
                "http://127.0.0.1:1/v1", "sk-real", "gpt-test", 2, true, interruptClient, objectMapper);
        assertThrows(ValidationException.class, () -> intGw.complete("sys", "hi"));
        assertTrue(Thread.interrupted());
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        private MutableClock(String iso) {
            this.instant = Instant.parse(iso);
        }

        void advanceSeconds(long sec) {
            instant = instant.plusSeconds(sec);
        }

        @Override
        public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override
        public Clock withZone(ZoneId zone) { return this; }
        @Override
        public Instant instant() { return instant; }
    }

    private static final class FailingHttpClient extends HttpClient {
        private final Exception failure;

        private FailingHttpClient(Exception failure) {
            this.failure = failure;
        }

        @Override
        public Optional<CookieHandler> cookieHandler() { return Optional.empty(); }
        @Override
        public Optional<Duration> connectTimeout() { return Optional.empty(); }
        @Override
        public Redirect followRedirects() { return Redirect.NEVER; }
        @Override
        public Optional<ProxySelector> proxy() { return Optional.empty(); }
        @Override
        public SSLContext sslContext() { return null; }
        @Override
        public SSLParameters sslParameters() { return null; }
        @Override
        public Optional<Authenticator> authenticator() { return Optional.empty(); }
        @Override
        public Version version() { return Version.HTTP_1_1; }
        @Override
        public Optional<Executor> executor() { return Optional.empty(); }

        @Override
        public <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> responseBodyHandler)
                throws IOException, InterruptedException {
            if (failure instanceof InterruptedException ie) {
                throw ie;
            }
            throw (IOException) failure;
        }

        @Override
        public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> responseBodyHandler) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <T> CompletableFuture<HttpResponse<T>> sendAsync(
                HttpRequest request, HttpResponse.BodyHandler<T> responseBodyHandler, HttpResponse.PushPromiseHandler<T> pushPromiseHandler) {
            throw new UnsupportedOperationException();
        }
    }
}
