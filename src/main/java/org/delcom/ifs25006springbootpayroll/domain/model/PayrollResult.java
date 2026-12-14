package org.delcom.ifs25006springbootpayroll.domain.model;

import org.delcom.ifs25006springbootpayroll.domain.entity.PayrollItem;

/**
 * Keluaran mesin hitung payroll berisi snapshot item slip beserta dasar bruto pajak.
 */
public record PayrollResult(
        PayrollItem item,
        long taxableGross
) {
}
