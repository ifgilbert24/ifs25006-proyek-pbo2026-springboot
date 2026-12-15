package org.delcom.ifs25006springbootpayroll.adapter.ai;

import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.model.AiChatMessage;
import org.delcom.ifs25006springbootpayroll.domain.model.AiHealthStatus;
import org.delcom.ifs25006springbootpayroll.domain.model.AiRequest;
import org.delcom.ifs25006springbootpayroll.domain.model.AiResponse;
import org.delcom.ifs25006springbootpayroll.domain.port.IAiGateway;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Adapter HTTP untuk endpoint OpenAI-compatible dengan SSE streaming, retry 1x, dan circuit breaker.
 */
public class OpenAiCompatibleGateway implements IAiGateway {

    /**
     * Pengaturan runtime gateway AI agar parameter konstruktor tetap ringkas.
     */
    public record GatewayOptions(
            int timeoutSeconds,
            boolean enabled,
            boolean streamEnabled,
            int defaultMaxTokens,
            long retryDelayMs
    ) {
    }

    private static final String KEY_CONTENT = "content";

    private final String endpoint;
    private final String apiKey;
    private final String model;
    private final int timeoutSeconds;
    private final boolean enabled;
    private final boolean streamEnabled;
    private final int defaultMaxTokens;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final long retryDelayMs;

    private int consecutiveFailures = 0;
    private Instant circuitOpenUntil = Instant.MIN;

    public OpenAiCompatibleGateway(
            String endpoint,
            String apiKey,
            String model,
            int timeoutSeconds,
            boolean enabled,
            ObjectMapper objectMapper
    ) {
        this(
                endpoint,
                apiKey,
                model,
                new GatewayOptions(timeoutSeconds, enabled, true, 900, 0L),
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(Math.max(1, timeoutSeconds))).build(),
                objectMapper,
                Clock.systemUTC()
        );
    }

    public OpenAiCompatibleGateway(
            String endpoint,
            String apiKey,
            String model,
            int timeoutSeconds,
            boolean enabled,
            HttpClient httpClient,
            ObjectMapper objectMapper
    ) {
        this(
                endpoint,
                apiKey,
                model,
                new GatewayOptions(timeoutSeconds, enabled, true, 900, 0L),
                httpClient,
                objectMapper,
                Clock.systemUTC()
        );
    }

    public OpenAiCompatibleGateway(
            String endpoint,
            String apiKey,
            String model,
            GatewayOptions options,
            HttpClient httpClient,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.endpoint = endpoint == null ? "" : endpoint.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null ? "" : model.trim();
        this.timeoutSeconds = Math.max(1, options.timeoutSeconds());
        this.enabled = options.enabled();
        this.streamEnabled = options.streamEnabled();
        this.defaultMaxTokens = Math.max(64, options.defaultMaxTokens());
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.retryDelayMs = Math.max(0L, options.retryDelayMs());
    }

    @Override
    public boolean isEnabled() {
        return enabled
                && !endpoint.isEmpty()
                && !apiKey.isEmpty()
                && !"key".equalsIgnoreCase(apiKey)
                && !model.isEmpty()
                && !"nama-model".equalsIgnoreCase(model);
    }

    @Override
    public AiResponse complete(AiRequest request) {
        ensureReady();
        long startNs = System.nanoTime();
        HttpRequest httpRequest = buildPostRequest(request, false);
        HttpResponse<String> response = sendWithRetry(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() / 100 != 2) {
            recordFailure();
            throw new ValidationException("Layanan AI mengembalikan status HTTP " + response.statusCode() + ".");
        }
        try {
            JsonNode root = objectMapper.readTree(response.body());
            String content = root.path("choices").path(0).path("message").path(KEY_CONTENT).asString("").trim();
            if (content.isBlank()) {
                recordFailure();
                throw new ValidationException("Respons AI kosong atau tidak dapat dibaca.");
            }
            int promptTokens = root.path("usage").path("prompt_tokens").asInt(0);
            int completionTokens = root.path("usage").path("completion_tokens").asInt(0);
            consecutiveFailures = 0;
            long latencyMs = (System.nanoTime() - startNs) / 1_000_000L;
            return new AiResponse(content, promptTokens, completionTokens, latencyMs);
        } catch (ValidationException ex) {
            throw ex;
        } catch (Exception ex) {
            recordFailure();
            throw new ValidationException("Format respons AI tidak valid.");
        }
    }

    @Override
    public AiResponse stream(AiRequest request, Consumer<String> onToken) {
        ensureReady();
        if (!streamEnabled) {
            AiResponse resp = complete(request);
            onToken.accept(resp.content());
            return resp;
        }
        long startNs = System.nanoTime();
        HttpRequest httpRequest = buildPostRequest(request, true);
        HttpResponse<Stream<String>> response = sendWithRetry(httpRequest, HttpResponse.BodyHandlers.ofLines());
        int status = response.statusCode();
        if (status == 400 || status == 422) {
            AiResponse fallback = complete(request);
            onToken.accept(fallback.content());
            return fallback;
        }
        if (status / 100 != 2) {
            recordFailure();
            throw new ValidationException("Layanan AI mengembalikan status HTTP " + status + ".");
        }
        StringBuilder collected = new StringBuilder();
        try (Stream<String> lines = response.body()) {
            lines.forEach(line -> consumeSseLine(line, collected, onToken));
        }
        String result = collected.toString().trim();
        if (result.isBlank()) {
            recordFailure();
            throw new ValidationException("Respons stream AI kosong.");
        }
        consecutiveFailures = 0;
        long latencyMs = (System.nanoTime() - startNs) / 1_000_000L;
        return new AiResponse(result, 0, 0, latencyMs);
    }

    @Override
    public AiHealthStatus statusSummary() {
        if (!isEnabled()) {
            return new AiHealthStatus(false, false, false, displayModel(), 0L, disabledReason());
        }
        return new AiHealthStatus(true, true, streamEnabled, displayModel(), 0L,
                "Terkonfigurasi (klik Uji Koneksi Endpoint untuk cek koneksi)");
    }

    @Override
    public AiHealthStatus health() {
        if (!isEnabled()) {
            return statusSummary();
        }
        try {
            AiResponse ping = complete(AiRequest.single("Balas singkat OK.", "ping", "health"));
            return new AiHealthStatus(true, true, streamEnabled, displayModel(), ping.latencyMs(), "Terhubung");
        } catch (ValidationException ex) {
            return new AiHealthStatus(true, false, streamEnabled, displayModel(), 0L, ex.getMessage());
        }
    }

    private String displayModel() {
        return model.isEmpty() ? "(belum diatur)" : model;
    }

    private String disabledReason() {
        if (!enabled) {
            return "AI dinonaktifkan (AI_ENABLED=false).";
        }
        List<String> missing = new ArrayList<>();
        if (endpoint.isEmpty()) {
            missing.add("OPENAI_ENDPOINT");
        }
        if (apiKey.isEmpty() || "key".equalsIgnoreCase(apiKey)) {
            missing.add("OPENAI_KEY");
        }
        if (model.isEmpty() || "nama-model".equalsIgnoreCase(model)) {
            missing.add("OPENAI_MODEL");
        }
        return "Belum dikonfigurasi di .env/server: " + String.join(", ", missing) + ".";
    }

    private void ensureReady() {
        if (!isEnabled()) {
            throw new ValidationException(
                    "Fitur AI belum aktif. Isi OPENAI_ENDPOINT, OPENAI_KEY, dan OPENAI_MODEL yang valid pada .env."
            );
        }
        if (consecutiveFailures >= 5 && Instant.now(clock).isBefore(circuitOpenUntil)) {
            throw new ValidationException("Layanan AI sedang dalam jeda pemulihan sementara. Coba sebentar lagi.");
        }
    }

    private HttpRequest buildPostRequest(AiRequest request, boolean stream) {
        String targetUrl = (endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint)
                + "/chat/completions";
        List<Map<String, String>> messages = request.messages().stream()
                .map(OpenAiCompatibleGateway::toPayloadMessage)
                .toList();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("temperature", request.temperature());
        payload.put("max_tokens", request.maxTokens() > 0 ? request.maxTokens() : defaultMaxTokens);
        payload.put("messages", messages);
        if (stream) {
            payload.put("stream", true);
        } else if (request.jsonMode()) {
            payload.put("response_format", Map.of("type", "json_object"));
        }

        String bodyJson = objectMapper.writeValueAsString(payload);
        return HttpRequest.newBuilder()
                .uri(URI.create(targetUrl))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(bodyJson, StandardCharsets.UTF_8))
                .build();
    }

    private <T> HttpResponse<T> sendWithRetry(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
        HttpResponse<T> response = sendOnce(request, handler);
        if (response.statusCode() == 429 || response.statusCode() >= 500) {
            if (retryDelayMs > 0L) {
                java.util.concurrent.locks.LockSupport.parkNanos(retryDelayMs * 1_000_000L);
            }
            return sendOnce(request, handler);
        }
        return response;
    }

    private <T> HttpResponse<T> sendOnce(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
        try {
            return httpClient.send(request, handler);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            recordFailure();
            throw new ValidationException("Permintaan AI terhenti atau melebihi batas waktu.");
        } catch (IOException ex) {
            recordFailure();
            throw new ValidationException("Layanan AI tidak dapat dihubungi saat ini.");
        }
    }

    private void consumeSseLine(String rawLine, StringBuilder collected, Consumer<String> onToken) {
        String trimmed = rawLine.trim();
        if (!trimmed.startsWith("data:")) {
            return;
        }
        String data = trimmed.substring(5).trim();
        if (data.isEmpty() || "[DONE]".equals(data)) {
            return;
        }
        try {
            JsonNode node = objectMapper.readTree(data);
            String delta = node.path("choices").path(0).path("delta").path(KEY_CONTENT).asString("");
            if (!delta.isEmpty()) {
                collected.append(delta);
                onToken.accept(delta);
            }
        } catch (Exception ignored) {
            // Abaikan potongan event non-JSON pada stream SSE
        }
    }

    private synchronized void recordFailure() {
        consecutiveFailures++;
        if (consecutiveFailures >= 5) {
            circuitOpenUntil = Instant.now(clock).plusSeconds(60);
        }
    }

    private static Map<String, String> toPayloadMessage(AiChatMessage msg) {
        return Map.of("role", msg.role().name().toLowerCase(Locale.ROOT), KEY_CONTENT, msg.content());
    }
}
