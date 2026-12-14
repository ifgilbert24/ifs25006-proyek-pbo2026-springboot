package org.delcom.ifs25006springbootpayroll.domain.model;

import org.delcom.ifs25006springbootpayroll.domain.entity.AdjustmentKind;

/**
 * Draf penyesuaian payroll hasil ekstraksi AI untuk ditinjau HR sebelum disimpan.
 */
public record AdjustmentDraft(
        String employeeNo,
        AdjustmentKind kind,
        String name,
        long amount,
        boolean taxable,
        String note
) {
}
