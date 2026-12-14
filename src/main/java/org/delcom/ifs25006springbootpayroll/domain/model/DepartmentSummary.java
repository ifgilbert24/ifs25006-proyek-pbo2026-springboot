package org.delcom.ifs25006springbootpayroll.domain.model;

/**
 * Ringkasan biaya penggajian per departemen pada satu periode.
 */
public record DepartmentSummary(
        String departmentName,
        int employeeCount,
        long totalGross,
        long totalDeductions,
        long totalPph21,
        long totalNet,
        long totalEmployerCost
) {
}
