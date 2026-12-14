package org.delcom.ifs25006springbootpayroll;

import com.sun.net.httpserver.HttpServer;
import org.delcom.ifs25006springbootpayroll.adapter.ai.OpenAiCompatibleGateway;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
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
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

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
        assertFalse(new OpenAiCompatibleGateway("https://ex.com/v1", "sk-1", "", 5, true, objectMapper).isEnabled());
        assertTrue(new OpenAiCompatibleGateway("https://ex.com/v1", "sk-1", "gpt-4o", 5, true, objectMapper).isEnabled());
    }

    @Test
    void completeDisabledThrowsValidationException() {
        OpenAiCompatibleGateway gw = new OpenAiCompatibleGateway("https://ex.com/v1", "key", "nama-model", 5, true, objectMapper);
        assertThrows(ValidationException.class, () -> gw.complete("sys", "usr"));
    }

    @Test
    void completeHandlesSuccessHttpErrorBlankAndMalformedResponses() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            int status = 200;
            String resp;
            if (body.contains("err-500")) {
                status = 500;
                resp = "{\"error\":\"fail\"}";
            } else if (body.contains("blank-content")) {
                resp = "{\"choices\":[{\"message\":{\"content\":\"   \"}}]}";
            } else if (body.contains("bad-json")) {
                resp = "{not-json";
            } else {
                resp = "{\"choices\":[{\"message\":{\"content\":\"  Ringkasan aman.  \"}}]}";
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
            OpenAiCompatibleGateway gw = new OpenAiCompatibleGateway(base + "/", "sk-real", "gpt-test", 5, true, objectMapper);
            assertEquals("Ringkasan aman.", gw.complete("sys", "ok"));

            OpenAiCompatibleGateway gwNoSlash = new OpenAiCompatibleGateway(base, "sk-real", "gpt-test", 5, true, objectMapper);
            assertThrows(ValidationException.class, () -> gwNoSlash.complete("sys", "err-500"));
            assertThrows(ValidationException.class, () -> gwNoSlash.complete("sys", "blank-content"));
            assertThrows(ValidationException.class, () -> gwNoSlash.complete("sys", "bad-json"));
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
