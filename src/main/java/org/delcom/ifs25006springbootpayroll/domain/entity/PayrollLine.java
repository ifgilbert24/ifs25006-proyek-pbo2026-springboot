package org.delcom.ifs25006springbootpayroll.domain.entity;

/**
 * Satu baris rincian komponen pendapatan, potongan, pajak, atau kontribusi perusahaan pada slip gaji.
 */
public record PayrollLine(
        int id,
        int itemId,
        LineKind kind,
        LineCode code,
        String label,
        long amount,
        boolean taxable
) {
    public PayrollLine(LineKind kind, LineCode code, String label, long amount, boolean taxable) {
        this(0, 0, kind, code, label, amount, taxable);
    }
}
