package org.delcom.ifs25006springbootpayroll.adapter.ai;

import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;
import org.delcom.ifs25006springbootpayroll.domain.port.IAiGateway;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Adapter HTTP untuk endpoint OpenAI-compatible menggunakan HttpClient bawaan JDK dan Jackson 3.
 */
public class OpenAiCompatibleGateway implements IAiGateway {

    private final String endpoint;
    private final String apiKey;
    private final String model;
    private final int timeoutSeconds;
    private final boolean enabled;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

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
                timeoutSeconds,
                enabled,
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(Math.max(1, timeoutSeconds)))
                        .build(),
                objectMapper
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
        this.endpoint = endpoint == null ? "" : endpoint.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model == null ? "" : model.trim();
        this.timeoutSeconds = Math.max(1, timeoutSeconds);
        this.enabled = enabled;
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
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
    public String complete(String systemPrompt, String userPrompt) {
        if (!isEnabled()) {
            throw new ValidationException(
                    "Fitur AI belum aktif. Isi OPENAI_ENDPOINT, OPENAI_KEY, dan OPENAI_MODEL yang valid pada .env."
            );
        }

        String targetUrl = (endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint)
                + "/chat/completions";

        Map<String, Object> payload = Map.of(
                "model", model,
                "temperature", 0.2,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );

        String bodyJson = objectMapper.writeValueAsString(payload);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(targetUrl))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(bodyJson, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ValidationException("Permintaan AI terhenti atau melebihi batas waktu.");
        } catch (IOException ex) {
            throw new ValidationException("Layanan AI tidak dapat dihubungi saat ini.");
        }

        if (response.statusCode() / 100 != 2) {
            throw new ValidationException("Layanan AI mengembalikan status HTTP " + response.statusCode() + ".");
        }

        String content = extractContent(response.body());
        if (content.isBlank()) {
            throw new ValidationException("Respons AI kosong atau tidak dapat dibaca.");
        }
        return content.trim();
    }

    private String extractContent(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            return root.path("choices").path(0).path("message").path("content").asString("");
        } catch (Exception ex) {
            throw new ValidationException("Format respons AI tidak valid.");
        }
    }
}
