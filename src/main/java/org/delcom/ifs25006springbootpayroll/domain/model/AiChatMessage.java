package org.delcom.ifs25006springbootpayroll.domain.model;

/**
 * Satu pesan percakapan AI dengan peran dan teks yang sudah disanitasi.
 */
public record AiChatMessage(
        AiMessageRole role,
        String content
) {
}
