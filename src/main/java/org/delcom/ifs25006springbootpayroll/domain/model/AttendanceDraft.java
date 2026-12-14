package org.delcom.ifs25006springbootpayroll.domain.model;

import java.math.BigDecimal;

/**
 * Draf absensi hasil ekstraksi AI untuk ditinjau HR sebelum disimpan.
 */
public record AttendanceDraft(
        String employeeNo,
        int presentDays,
        int sickDays,
        int leaveDays,
        int absentDays,
        BigDecimal overtimeWeekdayHours,
        BigDecimal overtimeRestdayHours
) {
}
