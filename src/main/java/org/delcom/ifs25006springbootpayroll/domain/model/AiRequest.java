package org.delcom.ifs25006springbootpayroll.domain.model;

import java.util.List;

/**
 * Permintaan terstruktur ke layanan AI beserta batas token, suhu, kode fitur, dan mode JSON.
 */
public record AiRequest(
        List<AiChatMessage> messages,
        double temperature,
        int maxTokens,
        String featureCode,
        boolean jsonMode
) {
    public static AiRequest single(String systemPrompt, String userPrompt, String featureCode) {
        return new AiRequest(
                List.of(
                        new AiChatMessage(AiMessageRole.SYSTEM, systemPrompt),
                        new AiChatMessage(AiMessageRole.USER, userPrompt)
                ),
                0.2,
                900,
                featureCode,
                false
        );
    }
}
