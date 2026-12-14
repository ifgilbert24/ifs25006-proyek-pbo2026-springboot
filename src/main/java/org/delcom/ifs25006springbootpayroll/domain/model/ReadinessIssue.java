package org.delcom.ifs25006springbootpayroll.domain.model;

/**
 * Satu temuan pemeriksaan kesiapan data sebelum hitung atau persetujuan payroll.
 */
public record ReadinessIssue(
        Severity severity,
        Integer employeeId,
        String employeeLabel,
        String message,
        String routeTarget
) {
}
