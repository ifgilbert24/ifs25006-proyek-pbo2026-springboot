package org.delcom.ifs25006springbootpayroll.domain.model;

import org.delcom.ifs25006springbootpayroll.domain.entity.TaxMethod;

/**
 * Baris rekapitulasi PPh 21 per karyawan pada satu periode.
 */
public record PphRecapRow(
        String employeeNo,
        String employeeName,
        String ptkpLabel,
        boolean hasNpwp,
        TaxMethod taxMethod,
        long grossIncome,
        long pph21
) {
}
