package org.delcom.ifs25006springbootpayroll.domain.model;

/**
 * Akumulasi tahun berjalan (YTD) sebelum periode yang sedang dihitung.
 */
public record YtdFigures(
        int monthsWorkedInYear,
        long prevTaxableGross,
        long prevEmployeeJhtJp,
        long prevPph21Paid
) {
    public static YtdFigures empty(int monthsWorkedInYear) {
        return new YtdFigures(monthsWorkedInYear, 0L, 0L, 0L);
    }
}
