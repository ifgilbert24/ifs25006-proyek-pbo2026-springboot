package org.delcom.ifs25006springbootpayroll.domain.model;

/**
 * Baris berkas transfer bank generik untuk satu karyawan.
 */
public record BankTransferRow(
        String employeeNo,
        String accountHolder,
        String bankName,
        String accountNo,
        long netPay,
        String reference
) {
}
