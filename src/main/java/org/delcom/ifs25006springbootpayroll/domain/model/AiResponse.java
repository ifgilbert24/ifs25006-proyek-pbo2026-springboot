package org.delcom.ifs25006springbootpayroll.domain.model;

/**
 * Respons layanan AI beserta metadata pemakaian token dan latensi.
 */
public record AiResponse(
        String content,
        int promptTokens,
        int completionTokens,
        long latencyMs
) {
}
