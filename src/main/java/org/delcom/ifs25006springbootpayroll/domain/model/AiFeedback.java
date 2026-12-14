package org.delcom.ifs25006springbootpayroll.domain.model;

import java.time.LocalDateTime;

/**
 * Umpan balik pengguna terhadap kualitas jawaban AI untuk pemantauan mutu.
 */
public record AiFeedback(
        int id,
        int userId,
        String featureCode,
        boolean helpful,
        String reason,
        LocalDateTime createdAt
) {
}
