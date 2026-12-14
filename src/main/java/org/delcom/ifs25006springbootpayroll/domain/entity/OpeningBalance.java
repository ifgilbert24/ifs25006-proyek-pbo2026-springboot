package org.delcom.ifs25006springbootpayroll.domain.entity;

import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;

/**
 * Saldo awal tahun berjalan untuk karyawan yang dimigrasikan di tengah tahun pajak.
 */
public class OpeningBalance {

    private int id;
    private final int employeeId;
    private final int year;
    private final int monthsCovered;
    private final long grossIncome;
    private final long employeeJhtJp;
    private final long pph21Paid;

    public OpeningBalance(
            int id,
            int employeeId,
            int year,
            int monthsCovered,
            long grossIncome,
            long employeeJhtJp,
            long pph21Paid
    ) {
        if (monthsCovered < 0 || monthsCovered > 11) {
            throw new ValidationException("Jumlah bulan saldo awal harus antara 0 dan 11.");
        }
        if (grossIncome < 0 || employeeJhtJp < 0 || pph21Paid < 0) {
            throw new ValidationException("Nilai saldo awal tidak boleh negatif.");
        }
        this.id = id;
        this.employeeId = employeeId;
        this.year = year;
        this.monthsCovered = monthsCovered;
        this.grossIncome = grossIncome;
        this.employeeJhtJp = employeeJhtJp;
        this.pph21Paid = pph21Paid;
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

    public int getYear() {
        return year;
    }

    public int getMonthsCovered() {
        return monthsCovered;
    }

    public long getGrossIncome() {
        return grossIncome;
    }

    public long getEmployeeJhtJp() {
        return employeeJhtJp;
    }

    public long getPph21Paid() {
        return pph21Paid;
    }
}
