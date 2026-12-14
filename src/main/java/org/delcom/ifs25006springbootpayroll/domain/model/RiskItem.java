package org.delcom.ifs25006springbootpayroll.domain.model;

/**
 * Satu temuan risiko deterministik pada run payroll untuk ditinjau HR dan Finance.
 */
public record RiskItem(
        String employeeNo,
        String category,
        String severity,
        int score,
        String detail
) {
}
