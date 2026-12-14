package org.delcom.ifs25006springbootpayroll.domain.entity;

import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Riwayat gaji pokok karyawan yang berlaku efektif mulai tanggal 1 suatu bulan.
 */
public class SalaryRecord {

    private int id;
    private final int employeeId;
    private final LocalDate effectiveFrom;
    private final long basicSalary;
    private final String reason;
    private final int createdBy;
    private final LocalDateTime createdAt;

    public SalaryRecord(
            int id,
            int employeeId,
            LocalDate effectiveFrom,
            long basicSalary,
            String reason,
            int createdBy,
            LocalDateTime createdAt
    ) {
        if (effectiveFrom == null || effectiveFrom.getDayOfMonth() != 1) {
            throw new ValidationException("Tanggal efektif gaji harus tanggal 1.");
        }
        if (basicSalary < 1 || basicSalary > 1_000_000_000L) {
            throw new ValidationException("Gaji pokok harus antara Rp 1 dan Rp 1.000.000.000.");
        }
        String cleanReason = reason == null ? null : reason.trim();
        if (cleanReason != null && cleanReason.length() > 200) {
            throw new ValidationException("Alasan perubahan gaji maksimal 200 karakter.");
        }
        this.id = id;
        this.employeeId = employeeId;
        this.effectiveFrom = effectiveFrom;
        this.basicSalary = basicSalary;
        this.reason = cleanReason;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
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

    public LocalDate getEffectiveFrom() {
        return effectiveFrom;
    }

    public long getBasicSalary() {
        return basicSalary;
    }

    public String getReason() {
        return reason;
    }

    public int getCreatedBy() {
        return createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
