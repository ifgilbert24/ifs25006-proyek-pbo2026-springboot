package org.delcom.ifs25006springbootpayroll.domain.model;

import java.util.List;

/**
 * Laporan agregat skor risiko run payroll beserta daftar temuan prioritas.
 */
public record RiskReport(
        int runId,
        int totalScore,
        List<RiskItem> items,
        String summaryNote
) {
}
