package org.delcom.ifs25006springbootpayroll.domain.model;

/**
 * Peringatan perbedaan data rekening karyawan saat ini dibanding snapshot run.
 */
public record BankMismatchWarning(
        String employeeNo,
        String employeeName,
        String snapshotBankSummary,
        String currentBankSummary
) {
}
