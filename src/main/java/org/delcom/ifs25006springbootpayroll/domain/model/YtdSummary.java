package org.delcom.ifs25006springbootpayroll.domain.model;

/**
 * Ringkasan penghasilan tahun berjalan (YTD) untuk beranda karyawan.
 */
public record YtdSummary(
        int year,
        int paidMonths,
        long totalGross,
        long totalPph21,
        long totalBpjsEmp,
        long totalNet
) {
}
