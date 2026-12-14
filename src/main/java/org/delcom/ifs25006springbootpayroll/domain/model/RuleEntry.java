package org.delcom.ifs25006springbootpayroll.domain.model;

import java.time.LocalDate;

/**
 * Satu baris aturan parameter penggajian berversi di basis data.
 */
public record RuleEntry(
        String code,
        String value,
        LocalDate effectiveFrom,
        String sourceNote
) {
}
