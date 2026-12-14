package org.delcom.ifs25006springbootpayroll.domain.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Satu baris rentang Tarif Efektif Rata-rata (TER) bulanan PPh 21.
 */
public record TerRate(
        String category,
        long lowerBound,
        Long upperBound,
        BigDecimal rate,
        LocalDate effectiveFrom
) {
    public boolean matches(long grossAmount) {
        return grossAmount >= lowerBound && (upperBound == null || grossAmount <= upperBound);
    }
}
