package org.delcom.ifs25006springbootpayroll.domain.port;

import org.delcom.ifs25006springbootpayroll.domain.model.AiHealthStatus;
import org.delcom.ifs25006springbootpayroll.domain.model.AiRequest;
import org.delcom.ifs25006springbootpayroll.domain.model.AiResponse;

import java.util.function.Consumer;

/**
 * Gerbang abstrak untuk layanan AI generatif dengan dukungan streaming, health check, dan mode uji deterministik.
 */
public interface IAiGateway {

    boolean isEnabled();

    AiResponse complete(AiRequest request);

    AiResponse stream(AiRequest request, Consumer<String> onToken);

    AiHealthStatus statusSummary();

    AiHealthStatus health();

    default String complete(String systemPrompt, String userPrompt) {
        return complete(AiRequest.single(systemPrompt, userPrompt, "legacy")).content();
    }
}
