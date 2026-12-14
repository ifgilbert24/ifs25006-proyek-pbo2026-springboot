package org.delcom.ifs25006springbootpayroll.domain.model;

import org.delcom.ifs25006springbootpayroll.domain.entity.RunStatus;

/**
 * Ringkasan total satu periode run payroll.
 */
public record PeriodSummary(
        int year,
        int month,
        RunStatus status,
        int employeeCount,
        long totalGross,
        long totalDeductions,
        long totalPph21,
        long totalNet,
        long totalEmployerCost
) {
}
