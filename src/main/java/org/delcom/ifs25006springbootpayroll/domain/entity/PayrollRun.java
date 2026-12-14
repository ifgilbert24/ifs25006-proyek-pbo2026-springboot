package org.delcom.ifs25006springbootpayroll.domain.entity;

import org.delcom.ifs25006springbootpayroll.domain.exception.InvalidStateException;
import org.delcom.ifs25006springbootpayroll.domain.exception.ValidationException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Eksekusi penggajian bulanan dengan siklus status DRAFT, CALCULATED, APPROVED, dan PAID.
 */
public class PayrollRun {

    private int id;
    private final int periodYear;
    private final int periodMonth;
    private RunStatus status;
    private int workingDays;
    private final int createdBy;
    private Integer calculatedBy;
    private LocalDateTime calculatedAt;
    private Integer approvedBy;
    private LocalDateTime approvedAt;
    private Integer paidBy;
    private LocalDateTime paidAt;
    private String rejectReason;
    private LocalDate rulesEffectiveDate;
    private long totalGross;
    private long totalDeductions;
    private long totalNet;
    private long totalPph21;
    private long totalEmployerCost;
    private int version;
    private final LocalDateTime createdAt;

    public PayrollRun(
            int id,
            int periodYear,
            int periodMonth,
            RunStatus status,
            int workingDays,
            int createdBy,
            Integer calculatedBy,
            LocalDateTime calculatedAt,
            Integer approvedBy,
            LocalDateTime approvedAt,
            Integer paidBy,
            LocalDateTime paidAt,
            String rejectReason,
            LocalDate rulesEffectiveDate,
            long totalGross,
            long totalDeductions,
            long totalNet,
            long totalPph21,
            long totalEmployerCost,
            int version,
            LocalDateTime createdAt
    ) {
        if (periodMonth < 1 || periodMonth > 12) {
            throw new ValidationException("Bulan periode harus antara 1 dan 12.");
        }
        if (workingDays < 1 || workingDays > 31) {
            throw new ValidationException("Hari kerja harus antara 1 dan 31.");
        }
        this.id = id;
        this.periodYear = periodYear;
        this.periodMonth = periodMonth;
        this.status = status;
        this.workingDays = workingDays;
        this.createdBy = createdBy;
        this.calculatedBy = calculatedBy;
        this.calculatedAt = calculatedAt;
        this.approvedBy = approvedBy;
        this.approvedAt = approvedAt;
        this.paidBy = paidBy;
        this.paidAt = paidAt;
        this.rejectReason = rejectReason;
        this.rulesEffectiveDate = rulesEffectiveDate;
        this.totalGross = totalGross;
        this.totalDeductions = totalDeductions;
        this.totalNet = totalNet;
        this.totalPph21 = totalPph21;
        this.totalEmployerCost = totalEmployerCost;
        this.version = version;
        this.createdAt = createdAt;
    }

    public void markCalculated(
            int actorId,
            LocalDateTime when,
            LocalDate rulesEffectiveDate,
            long totalGross,
            long totalDeductions,
            long totalNet,
            long totalPph21,
            long totalEmployerCost
    ) {
        if (status.isLocked()) {
            throw new InvalidStateException("Periode sudah dikunci dan tidak bisa diubah.");
        }
        this.status = RunStatus.CALCULATED;
        this.calculatedBy = actorId;
        this.calculatedAt = when;
        this.approvedBy = null;
        this.approvedAt = null;
        this.rejectReason = null;
        this.rulesEffectiveDate = rulesEffectiveDate;
        this.totalGross = totalGross;
        this.totalDeductions = totalDeductions;
        this.totalNet = totalNet;
        this.totalPph21 = totalPph21;
        this.totalEmployerCost = totalEmployerCost;
    }

    public void markStale() {
        if (status == RunStatus.CALCULATED) {
            this.status = RunStatus.DRAFT;
            this.rejectReason = null;
        }
    }

    public boolean isStale() {
        return status == RunStatus.DRAFT && calculatedAt != null && rejectReason == null;
    }

    public void approve(int actorId, LocalDateTime when) {
        if (status != RunStatus.CALCULATED) {
            throw new InvalidStateException("Run harus berstatus Terhitung sebelum disetujui.");
        }
        if (Objects.equals(calculatedBy, actorId)) {
            throw new ValidationException("Run harus disetujui oleh orang yang berbeda dari penghitungnya.");
        }
        this.status = RunStatus.APPROVED;
        this.approvedBy = actorId;
        this.approvedAt = when;
        this.rejectReason = null;
    }

    public void reject(String reason) {
        if (status != RunStatus.CALCULATED && status != RunStatus.APPROVED) {
            throw new InvalidStateException("Hanya run berstatus Terhitung atau Disetujui yang dapat ditolak.");
        }
        String cleanReason = reason == null ? "" : reason.trim();
        if (cleanReason.length() < 5 || cleanReason.length() > 300) {
            throw new ValidationException("Alasan penolakan wajib 5 sampai 300 karakter.");
        }
        this.status = RunStatus.DRAFT;
        this.approvedBy = null;
        this.approvedAt = null;
        this.rejectReason = cleanReason;
    }

    public void markPaid(int actorId, LocalDateTime paidAt) {
        if (status != RunStatus.APPROVED) {
            throw new InvalidStateException("Hanya run berstatus Disetujui yang dapat ditandai dibayar.");
        }
        this.status = RunStatus.PAID;
        this.paidBy = actorId;
        this.paidAt = paidAt;
    }

    public void incrementVersion() {
        this.version++;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public int getPeriodYear() {
        return periodYear;
    }

    public int getPeriodMonth() {
        return periodMonth;
    }

    public RunStatus getStatus() {
        return status;
    }

    public int getWorkingDays() {
        return workingDays;
    }

    public int getCreatedBy() {
        return createdBy;
    }

    public Integer getCalculatedBy() {
        return calculatedBy;
    }

    public LocalDateTime getCalculatedAt() {
        return calculatedAt;
    }

    public Integer getApprovedBy() {
        return approvedBy;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public Integer getPaidBy() {
        return paidBy;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public String getRejectReason() {
        return rejectReason;
    }

    public LocalDate getRulesEffectiveDate() {
        return rulesEffectiveDate;
    }

    public long getTotalGross() {
        return totalGross;
    }

    public long getTotalDeductions() {
        return totalDeductions;
    }

    public long getTotalNet() {
        return totalNet;
    }

    public long getTotalPph21() {
        return totalPph21;
    }

    public long getTotalEmployerCost() {
        return totalEmployerCost;
    }

    public int getVersion() {
        return version;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
