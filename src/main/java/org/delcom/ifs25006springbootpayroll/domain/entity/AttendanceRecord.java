package org.delcom.ifs25006springbootpayroll.domain.entity;

import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;

import java.math.BigDecimal;

/**
 * Rekapitulasi absensi dan jam lembur karyawan untuk satu periode bulan kalender.
 */
public class AttendanceRecord {

    private static final BigDecimal TWO = BigDecimal.valueOf(2);

    private int id;
    private final int employeeId;
    private final int periodYear;
    private final int periodMonth;
    private int presentDays;
    private int sickDays;
    private int leaveDays;
    private int absentDays;
    private BigDecimal overtimeWeekdayHours;
    private BigDecimal overtimeRestdayHours;

    public AttendanceRecord(
            int id,
            int employeeId,
            int periodYear,
            int periodMonth,
            int presentDays,
            int sickDays,
            int leaveDays,
            int absentDays,
            BigDecimal overtimeWeekdayHours,
            BigDecimal overtimeRestdayHours
    ) {
        validate(periodMonth, presentDays, sickDays, leaveDays, absentDays, overtimeWeekdayHours, overtimeRestdayHours);
        this.id = id;
        this.employeeId = employeeId;
        this.periodYear = periodYear;
        this.periodMonth = periodMonth;
        this.presentDays = presentDays;
        this.sickDays = sickDays;
        this.leaveDays = leaveDays;
        this.absentDays = absentDays;
        this.overtimeWeekdayHours = overtimeWeekdayHours;
        this.overtimeRestdayHours = overtimeRestdayHours;
    }

    public void update(
            int presentDays,
            int sickDays,
            int leaveDays,
            int absentDays,
            BigDecimal overtimeWeekdayHours,
            BigDecimal overtimeRestdayHours
    ) {
        validate(this.periodMonth, presentDays, sickDays, leaveDays, absentDays, overtimeWeekdayHours, overtimeRestdayHours);
        this.presentDays = presentDays;
        this.sickDays = sickDays;
        this.leaveDays = leaveDays;
        this.absentDays = absentDays;
        this.overtimeWeekdayHours = overtimeWeekdayHours;
        this.overtimeRestdayHours = overtimeRestdayHours;
    }

    public int totalDays() {
        return presentDays + sickDays + leaveDays + absentDays;
    }

    private static void validate(
            int periodMonth,
            int presentDays,
            int sickDays,
            int leaveDays,
            int absentDays,
            BigDecimal overtimeWeekdayHours,
            BigDecimal overtimeRestdayHours
    ) {
        if (periodMonth < 1 || periodMonth > 12) {
            throw new ValidationException("Bulan periode harus antara 1 dan 12.");
        }
        if (presentDays < 0 || sickDays < 0 || leaveDays < 0 || absentDays < 0) {
            throw new ValidationException("Jumlah hari absensi tidak boleh negatif.");
        }
        validateHalfHour(overtimeWeekdayHours, "Jam lembur hari kerja");
        validateHalfHour(overtimeRestdayHours, "Jam lembur hari istirahat");
    }

    private static void validateHalfHour(BigDecimal hours, String label) {
        if (hours == null || hours.compareTo(BigDecimal.ZERO) < 0
                || hours.multiply(TWO).stripTrailingZeros().scale() > 0) {
            throw new ValidationException(label + " tidak boleh negatif dan harus kelipatan 0,5.");
        }
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getEmployeeId() {
        return employeeId;
    }

    public int getPeriodYear() {
        return periodYear;
    }

    public int getPeriodMonth() {
        return periodMonth;
    }

    public int getPresentDays() {
        return presentDays;
    }

    public int getSickDays() {
        return sickDays;
    }

    public int getLeaveDays() {
        return leaveDays;
    }

    public int getAbsentDays() {
        return absentDays;
    }

    public BigDecimal getOvertimeWeekdayHours() {
        return overtimeWeekdayHours;
    }

    public BigDecimal getOvertimeRestdayHours() {
        return overtimeRestdayHours;
    }
}
