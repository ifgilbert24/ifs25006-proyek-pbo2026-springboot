package org.delcom.ifs25006springbootpayroll.domain.model;

/**
 * Hasil simulasi biaya penggajian deterministik tanpa menyimpan perubahan ke basis data.
 */
public record ScenarioResult(
        String label,
        int employeeCount,
        long monthlyGross,
        long monthlyPph21,
        long monthlyNet,
        long monthlyEmployerCost,
        long projectedTotalCost,
        int months
) {
}
